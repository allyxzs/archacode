package dev.archacode.api.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.archacode.api.analysis.AnalysisEngine;
import dev.archacode.api.analysis.BytecodeScanner;
import dev.archacode.api.analysis.DeadCodeDetector;
import dev.archacode.api.analysis.DuplicationDetector;
import dev.archacode.api.analysis.JavaSourceAnalyzer;
import dev.archacode.api.analysis.RefactoringAdvisor;
import dev.archacode.api.graph.GraphRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ControllersTest {

  @TempDir Path root;

  private AnalysisEngine realEngine() {
    return new AnalysisEngine(new JavaSourceAnalyzer(), new BytecodeScanner(),
        new DeadCodeDetector(), new DuplicationDetector(), new RefactoringAdvisor());
  }

  @Test
  void analyzeValidatesInput() throws IOException {
    var controller = new AnalyzeController(realEngine(), mock(GraphRepository.class));
    assertEquals(400, controller.analyze(null).getStatusCode().value());
    assertEquals(400, controller.analyze(Map.of()).getStatusCode().value());
    assertEquals(400, controller.analyze(Map.of("rootPath", "  ")).getStatusCode().value());
    assertEquals(400, controller.analyze(
        Map.of("rootPath", root.resolve("nao-existe").toString())).getStatusCode().value());
  }

  @Test
  void analyzeReturnsFullReportAndPersistsGraph() throws IOException {
    Files.writeString(root.resolve("App.java"), """
        public class App {
          public static void main(String[] args) { new App().vivo(); }
          void vivo() {}
          private void morto() {}
        }
        """);
    GraphRepository graph = mock(GraphRepository.class);
    when(graph.getGraphSnapshot(anyString())).thenReturn(Map.of("nodes", List.of(), "edges", List.of()));
    var controller = new AnalyzeController(realEngine(), graph);
    var response = controller.analyze(Map.of("rootPath", root.toString()));
    assertEquals(200, response.getStatusCode().value());
    Map<String, Object> body = response.getBody();
    assertNotNull(body);
    assertEquals(1, body.get("typeCount"));
    assertEquals(1, body.get("deadMethodCount"));
    assertTrue(String.valueOf(body.get("projectId")).contains("-"));
    verify(graph).replaceProject(anyString(), anyString(), anyString(), any());
  }

  @Test
  void projectIdIsDeterministicPerPath() {
    Path a = Path.of("/tmp/projetos/legado");
    Path b = Path.of("/tmp/outros/legado");
    assertEquals(AnalyzeController.projectIdFor(a, "legado"),
        AnalyzeController.projectIdFor(a, "legado"));
    assertTrue(!AnalyzeController.projectIdFor(a, "legado")
        .equals(AnalyzeController.projectIdFor(b, "legado")));
  }

  @Test
  void graphAndReportReturn404ForUnknownProject() {
    GraphRepository graph = mock(GraphRepository.class);
    when(graph.getGraphSnapshot("x")).thenReturn(null);
    when(graph.getReportData("x")).thenReturn(null);
    assertEquals(404, new GraphController(graph).getGraph("x").getStatusCode().value());
    assertEquals(404, new ReportController(graph).getReport("x").getStatusCode().value());
  }

  @Test
  void reportReflectsPersistedSummary() {
    GraphRepository graph = mock(GraphRepository.class);
    when(graph.getReportData("p1")).thenReturn(Map.ofEntries(
        Map.entry("name", "legado"),
        Map.entry("rootPath", "/tmp/legado"),
        Map.entry("typeCount", 12L),
        Map.entry("methodCount", 40L),
        Map.entry("deadMethodCount", 3L),
        Map.entry("duplicateGroups", 1L),
        Map.entry("averageComplexity", 6.5),
        Map.entry("maxComplexity", 34L),
        Map.entry("debtScore", 42.0),
        Map.entry("filesScanned", 12L),
        Map.entry("filesParsed", 11L),
        Map.entry("parseFailureCount", 1L),
        Map.entry("analyzedAt", "2026-12-14T00:00:00Z"),
        Map.entry("hotspots", List.of()),
        Map.entry("deadMethods", List.of("com.acme.A#morto()"))));
    var response = new ReportController(graph).getReport("p1");
    assertEquals(200, response.getStatusCode().value());
    var report = (dev.archacode.api.report.TechDebtReport) response.getBody();
    assertNotNull(report);
    assertEquals(12, report.getTotalTypes());
    assertEquals(40, report.getTotalMethods());
    assertEquals(3, report.getDeadMethodCount());
    assertEquals(42.0, report.getDebtScore());
    assertEquals(List.of("com.acme.A#morto()"), report.getDeadMethods());
  }
}
