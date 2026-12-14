package dev.archacode.api.graph;

import dev.archacode.api.analysis.AnalysisEngine.EngineResult;
import dev.archacode.api.analysis.CallEdge;
import dev.archacode.api.analysis.MethodInfo;
import dev.archacode.api.analysis.TypeDependency;
import dev.archacode.api.analysis.TypeInfo;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

/**
 * Acesso ao Neo4j com isolamento por projeto: todo nó de pacote/tipo/método
 * tem id prefixado pelo projeto ({@code projeto|idLocal}), então projetos
 * diferentes nunca compartilham nem sobrescrevem nós. Reanalisar o mesmo
 * caminho substitui o grafo anterior (sem tipos fantasmas) e a escrita é em
 * lotes UNWIND, não uma query por nó.
 */
@Repository
public class GraphRepository {

  private static final int BATCH = 500;

  private final Neo4jClient neo4jClient;

  public GraphRepository(Neo4jClient neo4jClient) {
    this.neo4jClient = neo4jClient;
  }

  private String scoped(String projectId, String localId) {
    return projectId + "|" + localId;
  }

  /** Substitui o grafo do projeto pelo resultado da escavação. */
  public void replaceProject(String projectId, String name, String rootPath, EngineResult result) {
    var source = result.getSource();
    neo4jClient.query("MATCH (n) WHERE n.id STARTS WITH $prefix DETACH DELETE n")
        .bind(projectId + "|").to("prefix")
        .run();
    neo4jClient.query(
        "MERGE (p:Project {id: $id}) SET p.name = $name, p.rootPath = $rootPath, "
            + "p.typeCount = $typeCount, p.methodCount = $methodCount, "
            + "p.deadMethodCount = $deadMethodCount, p.duplicateGroups = $duplicateGroups, "
            + "p.averageComplexity = $averageComplexity, p.maxComplexity = $maxComplexity, "
            + "p.debtScore = $debtScore, p.filesScanned = $filesScanned, "
            + "p.filesParsed = $filesParsed, p.parseFailureCount = $parseFailureCount, "
            + "p.analyzedAt = $analyzedAt")
        .bind(projectId).to("id")
        .bind(name).to("name")
        .bind(rootPath).to("rootPath")
        .bind(source.getTypes().size()).to("typeCount")
        .bind(source.getMethods().size()).to("methodCount")
        .bind(result.getDeadMethods().size()).to("deadMethodCount")
        .bind(result.getDuplicates().size()).to("duplicateGroups")
        .bind(result.getAverageComplexity()).to("averageComplexity")
        .bind(result.getMaxComplexity()).to("maxComplexity")
        .bind(result.getDebtScore()).to("debtScore")
        .bind(source.getFilesScanned()).to("filesScanned")
        .bind(source.getFilesParsed()).to("filesParsed")
        .bind(source.getParseFailures().size()).to("parseFailureCount")
        .bind(Instant.now().toString()).to("analyzedAt")
        .run();

    Set<String> deadIds = result.getDeadMethods().stream()
        .map(d -> d.id()).collect(Collectors.toSet());

    List<Map<String, Object>> packages = source.getTypes().stream()
        .map(TypeInfo::getPackageName).distinct()
        .map(pkg -> Map.<String, Object>of(
            "id", scoped(projectId, "pkg:" + pkg), "name", pkg))
        .toList();
    runBatches(
        "UNWIND $rows AS row MERGE (pkg:Package {id: row.id}) SET pkg.name = row.name "
            + "WITH pkg MATCH (p:Project {id: $projectId}) MERGE (p)-[:CONTAINS]->(pkg)",
        projectId, packages);

    List<Map<String, Object>> types = new ArrayList<>();
    for (TypeInfo t : source.getTypes()) {
      Map<String, Object> row = new HashMap<>();
      row.put("id", scoped(projectId, t.getId()));
      row.put("localId", t.getId());
      row.put("fqcn", t.getFqcn());
      row.put("simpleName", t.getSimpleName());
      row.put("kind", t.getKind());
      row.put("packageName", t.getPackageName());
      row.put("complexity", t.getComplexity());
      row.put("lineCount", t.getLineCount());
      row.put("sourcePath", t.getSourcePath());
      row.put("methodCount", t.getMethodCount());
      row.put("packageId", scoped(projectId, "pkg:" + t.getPackageName()));
      types.add(row);
    }
    runBatches(
        "UNWIND $rows AS row MERGE (t:Type {id: row.id}) "
            + "SET t.localId = row.localId, t.fqcn = row.fqcn, t.simpleName = row.simpleName, "
            + "t.kind = row.kind, t.packageName = row.packageName, "
            + "t.complexity = row.complexity, t.lineCount = row.lineCount, "
            + "t.sourcePath = row.sourcePath, t.methodCount = row.methodCount "
            + "WITH t, row MATCH (pkg:Package {id: row.packageId}) MERGE (pkg)-[:DECLARES]->(t) "
            + "WITH t MATCH (p:Project {id: $projectId}) MERGE (p)-[:HAS_TYPE]->(t)",
        projectId, types);

    List<Map<String, Object>> methods = new ArrayList<>();
    for (MethodInfo m : source.getMethods()) {
      Map<String, Object> row = new HashMap<>();
      row.put("id", scoped(projectId, m.getId()));
      row.put("localId", m.getId());
      row.put("typeId", scoped(projectId, m.getTypeId()));
      row.put("name", m.getName());
      row.put("signature", m.getSignature());
      row.put("complexity", m.getComplexity());
      row.put("lineCount", m.getLineCount());
      row.put("visibility", m.getVisibility());
      row.put("entryPoint", m.isEntryPoint());
      row.put("potentiallyDead", deadIds.contains(m.getId()));
      methods.add(row);
    }
    runBatches(
        "UNWIND $rows AS row MERGE (m:Method {id: row.id}) "
            + "SET m.localId = row.localId, m.name = row.name, m.signature = row.signature, "
            + "m.complexity = row.complexity, m.lineCount = row.lineCount, "
            + "m.visibility = row.visibility, m.entryPoint = row.entryPoint, "
            + "m.potentiallyDead = row.potentiallyDead "
            + "WITH m, row MATCH (t:Type {id: row.typeId}) MERGE (t)-[:DECLARES]->(m)",
        projectId, methods);

    List<Map<String, Object>> calls = new ArrayList<>();
    for (CallEdge call : source.getCalls()) {
      calls.add(Map.of(
          "source", scoped(projectId, call.getSource()),
          "target", scoped(projectId, call.getTarget()),
          "count", call.getCount()));
    }
    runBatches(
        "UNWIND $rows AS row MATCH (a:Method {id: row.source}), (b:Method {id: row.target}) "
            + "MERGE (a)-[r:CALLS]->(b) SET r.count = row.count",
        projectId, calls);

    List<Map<String, Object>> deps = new ArrayList<>();
    for (TypeDependency dep : source.getTypeDependencies()) {
      deps.add(Map.of(
          "source", scoped(projectId, dep.getSource()),
          "target", scoped(projectId, dep.getTarget()),
          "kind", dep.getKind(),
          "count", dep.getCount()));
    }
    runBatches(
        "UNWIND $rows AS row MATCH (a:Type {id: row.source}), (b:Type {id: row.target}) "
            + "MERGE (a)-[r:DEPENDS_ON {kind: row.kind}]->(b) SET r.count = row.count",
        projectId, deps);
  }

  private void runBatches(String cypher, String projectId, List<Map<String, Object>> rows) {
    for (int i = 0; i < rows.size(); i += BATCH) {
      List<Map<String, Object>> batch = rows.subList(i, Math.min(rows.size(), i + BATCH));
      neo4jClient.query(cypher)
          .bind(projectId).to("projectId")
          .bind(new ArrayList<>(batch)).to("rows")
          .run();
    }
  }

  public boolean projectExists(String projectId) {
    return neo4jClient.query("MATCH (p:Project {id: $id}) RETURN count(p) AS c")
        .bind(projectId).to("id")
        .fetchAs(Long.class)
        .one()
        .map(c -> c > 0)
        .orElse(false);
  }

  /** Snapshot do grafo (nós e arestas agregadas) ou null se o projeto não existe. */
  public Map<String, Object> getGraphSnapshot(String projectId) {
    if (!projectExists(projectId)) {
      return null;
    }
    List<Map<String, Object>> nodes = neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(t:Type) "
            + "RETURN t.localId AS id, t.fqcn AS fqcn, t.simpleName AS name, t.kind AS kind, "
            + "t.packageName AS packageName, t.complexity AS complexity, "
            + "t.lineCount AS lineCount, t.sourcePath AS sourcePath, "
            + "t.methodCount AS methodCount ORDER BY t.fqcn")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all()
        .stream()
        .map(row -> (Map<String, Object>) new LinkedHashMap<String, Object>((Map<String, Object>) row))
        .toList();

    List<Map<String, Object>> edges = new ArrayList<>();
    neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(a:Type)-[:DECLARES]->(ma:Method) "
            + "MATCH (ma)-[r:CALLS]->(mb:Method)<-[:DECLARES]-(b:Type) "
            + "WHERE a <> b "
            + "RETURN a.localId AS source, b.localId AS target, sum(r.count) AS count")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all()
        .forEach(row -> {
          Map<String, Object> edge = new LinkedHashMap<>();
          edge.put("source", row.get("source"));
          edge.put("target", row.get("target"));
          edge.put("kind", "chamada");
          edge.put("count", ((Number) row.get("count")).intValue());
          edges.add(edge);
        });
    neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(a:Type)-[r:DEPENDS_ON]->(b:Type) "
            + "WHERE r.kind <> 'chamada' "
            + "RETURN a.localId AS source, b.localId AS target, r.kind AS kind, r.count AS count")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all()
        .forEach(row -> {
          Map<String, Object> edge = new LinkedHashMap<>();
          edge.put("source", row.get("source"));
          edge.put("target", row.get("target"));
          edge.put("kind", row.get("kind"));
          edge.put("count", ((Number) row.get("count")).intValue());
          edges.add(edge);
        });

    Map<String, Object> snapshot = new LinkedHashMap<>();
    snapshot.put("nodes", nodes);
    snapshot.put("edges", edges);
    return snapshot;
  }

  /** Dados do relatório a partir do grafo persistido, ou null se não existe. */
  public Map<String, Object> getReportData(String projectId) {
    Map<String, Object> project = neo4jClient.query(
        "MATCH (p:Project {id: $id}) RETURN p.name AS name, p.rootPath AS rootPath, "
            + "p.typeCount AS typeCount, p.methodCount AS methodCount, "
            + "p.deadMethodCount AS deadMethodCount, p.duplicateGroups AS duplicateGroups, "
            + "p.averageComplexity AS averageComplexity, p.maxComplexity AS maxComplexity, "
            + "p.debtScore AS debtScore, p.filesScanned AS filesScanned, "
            + "p.filesParsed AS filesParsed, p.parseFailureCount AS parseFailureCount, "
            + "p.analyzedAt AS analyzedAt")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .one()
        .map(row -> (Map<String, Object>) new LinkedHashMap<String, Object>((Map<String, Object>) row))
        .orElse(null);
    if (project == null) {
      return null;
    }
    List<Map<String, Object>> hotspots = neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(t:Type) "
            + "RETURN t.localId AS id, t.fqcn AS fqcn, t.simpleName AS name, t.kind AS kind, "
            + "t.packageName AS packageName, t.complexity AS complexity, "
            + "t.lineCount AS lineCount, t.sourcePath AS sourcePath, "
            + "t.methodCount AS methodCount "
            + "ORDER BY t.complexity DESC, t.lineCount DESC LIMIT 10")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all()
        .stream()
        .map(row -> (Map<String, Object>) new LinkedHashMap<String, Object>((Map<String, Object>) row))
        .toList();
    List<String> deadMethods = neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(:Type)-[:DECLARES]->(m:Method) "
            + "WHERE m.potentiallyDead = true RETURN m.localId AS id ORDER BY m.localId LIMIT 500")
        .bind(projectId).to("id")
        .fetchAs(String.class)
        .all()
        .stream()
        .toList();
    project.put("hotspots", hotspots);
    project.put("deadMethods", deadMethods);
    return project;
  }
}
