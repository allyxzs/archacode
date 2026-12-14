package dev.archacode.api.analysis;

import dev.archacode.api.analysis.AnalysisEngine.EngineResult;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monta a resposta JSON da escavação (API e CLI compartilham o formato).
 * Listas grandes são limitadas com contadores honestos de truncamento.
 */
public final class AnalysisPresenter {

  static final int MAX_SUGGESTIONS = 300;
  static final int MAX_METHODS = 5_000;
  static final int MAX_DEAD = 500;
  static final int MAX_FAILURES = 100;

  private AnalysisPresenter() {}

  public static Map<String, Object> toResponse(String projectId, String projectName,
      String rootPath, EngineResult result) {
    var source = result.getSource();
    Map<String, Object> response = new LinkedHashMap<>();
    response.put("projectId", projectId);
    response.put("projectName", projectName);
    response.put("rootPath", rootPath);
    response.put("typeCount", source.getTypes().size());
    response.put("methodCount", source.getMethods().size());
    response.put("callCount", source.getCalls().size());
    response.put("ambiguousCalls", source.getAmbiguousCalls());
    response.put("unresolvedCalls", source.getUnresolvedCalls());
    response.put("deadMethodCount", result.getDeadMethods().size());
    response.put("duplicateGroups", result.getDuplicates().size());
    response.put("filesScanned", source.getFilesScanned());
    response.put("filesParsed", source.getFilesParsed());
    response.put("truncated", source.isTruncated());
    response.put("parseFailures", source.getParseFailures().stream()
        .limit(MAX_FAILURES)
        .map(f -> Map.of("file", f.file(), "message", f.message()))
        .toList());
    response.put("parseFailureCount", source.getParseFailures().size());

    Map<String, Object> report = new LinkedHashMap<>();
    report.put("typeCount", source.getTypes().size());
    report.put("methodCount", source.getMethods().size());
    report.put("deadMethodCount", result.getDeadMethods().size());
    report.put("duplicateGroups", result.getDuplicates().size());
    report.put("averageComplexity", result.getAverageComplexity());
    report.put("maxComplexity", result.getMaxComplexity());
    report.put("debtScore", result.getDebtScore());
    report.put("hotspots", result.getHotspots().stream().map(AnalysisPresenter::typeMap).toList());
    response.put("report", report);

    response.put("deadMethods", result.getDeadMethods().stream().limit(MAX_DEAD).map(d -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", d.id());
      m.put("typeFqcn", d.typeFqcn());
      m.put("signature", d.signature());
      m.put("visibility", d.visibility());
      m.put("confidence", d.confidence());
      m.put("reason", d.reason());
      return m;
    }).toList());
    response.put("duplicates", result.getDuplicates().stream().map(g -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("fingerprint", g.getFingerprint());
      m.put("locations", g.getLocations());
      m.put("statementCount", g.getStatementCount());
      return m;
    }).toList());
    response.put("suggestions", result.getSuggestions().stream()
        .limit(MAX_SUGGESTIONS).map(s -> {
          Map<String, Object> m = new LinkedHashMap<>();
          m.put("target", s.getTarget());
          m.put("kind", s.getKind());
          m.put("severity", s.getSeverity());
          m.put("message", s.getMessage());
          return m;
        }).toList());
    response.put("suggestionCount", result.getSuggestions().size());

    var bytecode = result.getBytecode();
    Map<String, Object> bytecodeMap = new LinkedHashMap<>();
    bytecodeMap.put("classesScanned", bytecode.getClassesScanned());
    bytecodeMap.put("classFilesFound", bytecode.getClassFilesFound());
    bytecodeMap.put("truncated", bytecode.isTruncated());
    bytecodeMap.put("externalReferences", bytecode.getExternalReferences());
    bytecodeMap.put("dependencies", bytecode.getDependencies().stream().map(d -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("source", d.source());
      m.put("target", d.target());
      m.put("references", d.references());
      return m;
    }).toList());
    bytecodeMap.put("failures", bytecode.getFailures().stream().limit(MAX_FAILURES).toList());
    response.put("bytecode", bytecodeMap);

    response.put("methods", source.getMethods().stream().limit(MAX_METHODS).map(m -> {
      Map<String, Object> map = new LinkedHashMap<>();
      map.put("id", m.getId());
      map.put("typeId", m.getTypeId());
      map.put("typeFqcn", m.getTypeFqcn());
      map.put("name", m.getName());
      map.put("signature", m.getSignature());
      map.put("complexity", m.getComplexity());
      map.put("lineCount", m.getLineCount());
      map.put("visibility", m.getVisibility());
      map.put("entryPoint", m.isEntryPoint());
      map.put("entryReason", m.getEntryReason());
      return map;
    }).toList());
    response.put("methodsTruncated", source.getMethods().size() > MAX_METHODS);
    response.put("graph", buildGraph(result));
    return response;
  }

  /** Grafo de tipos: nós com métricas, arestas agregadas de chamada/dependência. */
  public static Map<String, Object> buildGraph(EngineResult result) {
    var source = result.getSource();
    Map<String, Integer> deadByType = new HashMap<>();
    for (var dead : result.getDeadMethods()) {
      String typeId = dead.id().substring(0, dead.id().indexOf('#'));
      deadByType.merge(typeId, 1, Integer::sum);
    }
    List<Map<String, Object>> nodes = new ArrayList<>();
    for (TypeInfo t : source.getTypes()) {
      Map<String, Object> node = typeMap(t);
      node.put("deadMethodCount", deadByType.getOrDefault(t.getId(), 0));
      nodes.add(node);
    }
    Map<String, String> methodOwner = new HashMap<>();
    for (MethodInfo m : source.getMethods()) {
      methodOwner.put(m.getId(), m.getTypeId());
    }
    Map<String, Map<String, Object>> edgeMap = new LinkedHashMap<>();
    for (CallEdge call : source.getCalls()) {
      String from = methodOwner.get(call.getSource());
      String to = methodOwner.get(call.getTarget());
      if (from == null || to == null || from.equals(to)) {
        continue;
      }
      addEdge(edgeMap, from, to, "chamada", call.getCount());
    }
    for (TypeDependency dep : source.getTypeDependencies()) {
      if (dep.getKind().equals("chamada")) {
        continue; // já agregada pelas arestas de chamada
      }
      addEdge(edgeMap, dep.getSource(), dep.getTarget(), dep.getKind(), dep.getCount());
    }
    Map<String, Object> graph = new LinkedHashMap<>();
    graph.put("nodes", nodes);
    graph.put("edges", new ArrayList<>(edgeMap.values()));
    return graph;
  }

  private static void addEdge(Map<String, Map<String, Object>> edgeMap,
      String from, String to, String kind, int count) {
    String key = from + "->" + to + ":" + kind;
    Map<String, Object> edge = edgeMap.computeIfAbsent(key, k -> {
      Map<String, Object> e = new LinkedHashMap<>();
      e.put("source", from);
      e.put("target", to);
      e.put("kind", kind);
      e.put("count", 0);
      return e;
    });
    edge.put("count", (Integer) edge.get("count") + count);
  }

  public static Map<String, Object> typeMap(TypeInfo t) {
    Map<String, Object> map = new LinkedHashMap<>();
    map.put("id", t.getId());
    map.put("fqcn", t.getFqcn());
    map.put("name", t.getSimpleName());
    map.put("kind", t.getKind());
    map.put("packageName", t.getPackageName());
    map.put("complexity", t.getComplexity());
    map.put("lineCount", t.getLineCount());
    map.put("sourcePath", t.getSourcePath());
    map.put("methodCount", t.getMethodCount());
    return map;
  }
}
