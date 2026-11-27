package dev.archacode.api.web;

import dev.archacode.api.graph.GraphRepository;
import dev.archacode.api.report.TechDebtReport;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Relatório de dívida técnica consolidado por projeto. */
@RestController
@RequestMapping("/api/report")
public class ReportController {

  private final GraphRepository graph;

  public ReportController(GraphRepository graph) {
    this.graph = graph;
  }

  @GetMapping("/{projectId}")
  public TechDebtReport getReport(@PathVariable String projectId) {
    Map<String, Object> snapshot = graph.getGraphSnapshot(projectId);
    List<Map<String, Object>> nodes =
        (List<Map<String, Object>>) (List<?>) snapshot.get("nodes");
    int totalTypes = nodes == null ? 0 : nodes.size();
    int maxComplexity = 0;
    int sum = 0;
    for (Map<String, Object> n : nodes) {
      int c = ((Number) n.get("complexity")).intValue();
      sum += c;
      if (c > maxComplexity) {
        maxComplexity = c;
      }
    }
    double avg = totalTypes == 0 ? 0 : (double) sum / totalTypes;
    double debtScore = Math.min(100, avg * 4 + maxComplexity * 0.5);
    return new TechDebtReport(projectId, totalTypes, 0, 0, 0,
        avg, maxComplexity, List.of(), debtScore);
  }
}
