package dev.archacode.api.web;

import dev.archacode.api.graph.GraphRepository;
import dev.archacode.api.report.TechDebtReport;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Relatório de dívida técnica consolidado por projeto, a partir do grafo. */
@RestController
@RequestMapping("/api/report")
public class ReportController {

  private final GraphRepository graph;

  public ReportController(GraphRepository graph) {
    this.graph = graph;
  }

  @GetMapping("/{projectId}")
  public ResponseEntity<?> getReport(@PathVariable String projectId) {
    Map<String, Object> data = graph.getReportData(projectId);
    if (data == null) {
      return ResponseEntity.status(404)
          .body(Map.of("error", "projeto não encontrado: " + projectId));
    }
    @SuppressWarnings("unchecked")
    List<Map<String, Object>> hotspots = (List<Map<String, Object>>) data.get("hotspots");
    @SuppressWarnings("unchecked")
    List<String> deadMethods = (List<String>) data.get("deadMethods");
    TechDebtReport report = new TechDebtReport(
        projectId,
        String.valueOf(data.get("name")),
        String.valueOf(data.get("rootPath")),
        intOf(data, "typeCount"),
        intOf(data, "methodCount"),
        intOf(data, "deadMethodCount"),
        intOf(data, "duplicateGroups"),
        doubleOf(data, "averageComplexity"),
        intOf(data, "maxComplexity"),
        hotspots == null ? List.of() : hotspots,
        deadMethods == null ? List.of() : deadMethods,
        doubleOf(data, "debtScore"),
        intOf(data, "filesScanned"),
        intOf(data, "filesParsed"),
        intOf(data, "parseFailureCount"),
        data.get("analyzedAt") == null ? null : String.valueOf(data.get("analyzedAt")));
    return ResponseEntity.ok(report);
  }

  private int intOf(Map<String, Object> data, String key) {
    Object value = data.get(key);
    return value instanceof Number n ? n.intValue() : 0;
  }

  private double doubleOf(Map<String, Object> data, String key) {
    Object value = data.get(key);
    return value instanceof Number n ? n.doubleValue() : 0;
  }
}
