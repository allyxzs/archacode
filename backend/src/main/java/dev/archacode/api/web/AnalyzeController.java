package dev.archacode.api.web;

import dev.archacode.api.analysis.DuplicationDetector;
import dev.archacode.api.analysis.JavaSourceAnalyzer;
import dev.archacode.api.analysis.JavaSourceAnalyzer.AnalysisResult;
import dev.archacode.api.analysis.RefactoringAdvisor;
import dev.archacode.api.graph.GraphRepository;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inicia a análise de um projeto Java a partir de um caminho local.
 * A resposta inclui métricas consolidadas, sugestões de refatoração
 * e um snapshot do grafo para visualização.
 */
@RestController
@RequestMapping("/api/analyze")
public class AnalyzeController {

  private final JavaSourceAnalyzer analyzer;
  private final GraphRepository graph;
  private final DuplicationDetector duplicationDetector;
  private final RefactoringAdvisor refactoringAdvisor;

  public AnalyzeController(JavaSourceAnalyzer analyzer, GraphRepository graph,
      DuplicationDetector duplicationDetector, RefactoringAdvisor refactoringAdvisor) {
    this.analyzer = analyzer;
    this.graph = graph;
    this.duplicationDetector = duplicationDetector;
    this.refactoringAdvisor = refactoringAdvisor;
  }

  @PostMapping
  public ResponseEntity<Map<String, Object>> analyze(@RequestBody Map<String, String> body)
      throws IOException {
    String rootPath = body.get("rootPath");
    if (rootPath == null || rootPath.isBlank()) {
      return ResponseEntity.badRequest().body(Map.of("error", "rootPath é obrigatório"));
    }
    Path root = Path.of(rootPath);
    if (!java.nio.file.Files.isDirectory(root)) {
      return ResponseEntity.badRequest().body(Map.of("error", "diretório não encontrado"));
    }

    String projectId = UUID.randomUUID().toString();
    AnalysisResult result = analyzer.analyze(root);

    graph.upsertProject(projectId, root.getFileName().toString(), rootPath);
    for (var t : result.getTypes()) {
      graph.upsertPackage(projectId, t.getPackageName());
      graph.upsertType(projectId, t.getId(), t.getFqcn(), t.getSimpleName(), t.getKind(),
          t.getComplexity(), t.getLineCount(), t.getPackageName());
    }
    for (var m : result.getMethods()) {
      graph.upsertMethod(m.getTypeFqcn(), m.getId(), m.getSignature(),
          m.getComplexity(), false);
    }

    int duplicateGroups = duplicationDetector.detect(result.getTypes()).size();
    var suggestions = refactoringAdvisor.advise(result.getTypes(), List.of());

    int typeCount = result.getTypes().size();
    int maxComplexity = result.getTypes().stream()
        .mapToInt(dev.archacode.api.analysis.TypeInfo::getComplexity).max().orElse(0);
    double avgComplexity = typeCount == 0 ? 0 : result.getTypes().stream()
        .mapToInt(dev.archacode.api.analysis.TypeInfo::getComplexity).average().orElse(0);
    double debtScore = Math.min(100, avgComplexity * 4 + maxComplexity * 0.5);

    Map<String, Object> report = new HashMap<>();
    report.put("typeCount", typeCount);
    report.put("methodCount", result.getMethods().size());
    report.put("duplicateGroups", duplicateGroups);
    report.put("averageComplexity", avgComplexity);
    report.put("maxComplexity", maxComplexity);
    report.put("debtScore", debtScore);

    Map<String, Object> response = new HashMap<>();
    response.put("projectId", projectId);
    response.put("typeCount", typeCount);
    response.put("methodCount", result.getMethods().size());
    response.put("duplicateGroups", duplicateGroups);
    response.put("report", report);
    response.put("suggestions", suggestions);
    response.put("graph", graph.getGraphSnapshot(projectId));
    return ResponseEntity.ok(response);
  }
}
