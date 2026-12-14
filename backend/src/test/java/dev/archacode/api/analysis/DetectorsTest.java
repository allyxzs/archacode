package dev.archacode.api.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DetectorsTest {

  @TempDir Path root;

  private JavaSourceAnalyzer.AnalysisResult analyze(String file, String content)
      throws IOException {
    Path target = root.resolve(file);
    Files.createDirectories(target.getParent());
    Files.writeString(target, content);
    return new JavaSourceAnalyzer().analyze(root);
  }

  @Test
  void deadCodeFollowsReachabilityFromEntryPoints() throws IOException {
    var result = analyze("App.java", """
        public class App {
          public static void main(String[] args) { new App().vivo(); }
          void vivo() { ajudante(); }
          private void ajudante() {}
          private void esquecido() { soEleChama(); }
          private void soEleChama() {}
          public void apiPublica() {}
          private void recursivo() { recursivo(); }
        }
        """);
    var dead = new DeadCodeDetector().detect(result.getMethods(), result.getCalls());
    List<String> names = dead.stream().map(d -> d.signature()).toList();
    assertTrue(names.contains("esquecido()"), names.toString());
    assertTrue(names.contains("soEleChama()"), names.toString());
    assertTrue(names.contains("recursivo()"), names.toString());
    assertTrue(names.contains("apiPublica()"), names.toString());
    assertTrue(names.stream().noneMatch(n -> n.startsWith("vivo")), names.toString());
    assertTrue(names.stream().noneMatch(n -> n.startsWith("ajudante")), names.toString());
    var esquecido = dead.stream()
        .filter(d -> d.signature().equals("esquecido()")).findFirst().orElseThrow();
    assertEquals("alta", esquecido.confidence());
    var api = dead.stream()
        .filter(d -> d.signature().equals("apiPublica()")).findFirst().orElseThrow();
    assertEquals("media", api.confidence());
  }

  @Test
  void libraryWithoutEntryPointsTreatsPublicApiAsRoot() throws IOException {
    var result = analyze("Biblioteca.java", """
        public class Biblioteca {
          public int calcular(int x) { return dobrar(x); }
          private int dobrar(int x) { return x * 2; }
          private int esquecido() { return 0; }
        }
        """);
    var dead = new DeadCodeDetector().detect(result.getMethods(), result.getCalls());
    List<String> names = dead.stream().map(d -> d.signature()).toList();
    assertEquals(List.of("esquecido()"), names);
  }

  @Test
  void duplicationFindsStructuralClonesAndIgnoresTrivialBodies() throws IOException {
    String body = """
          int total = 0;
          for (int i = 0; i < valores.length; i++) {
            if (valores[i] > limite) {
              total += valores[i] * 2;
            } else {
              total += 1;
            }
          }
          if (total > 1000) {
            total = 1000;
          }
          return total;
        """;
    Path a = root.resolve("com/acme/CalculadoraA.java");
    Path b = root.resolve("com/outra/CalculadoraB.java");
    Files.createDirectories(a.getParent());
    Files.createDirectories(b.getParent());
    Files.writeString(a, "package com.acme;\npublic class CalculadoraA {\n"
        + "  public int somar(int[] valores, int limite) {\n" + body + "  }\n"
        + "  public int getValor() { return 42; }\n}\n");
    Files.writeString(b, "package com.outra;\npublic class CalculadoraB {\n"
        + "  public int totalizar(int[] numeros, int teto) {\n"
        + body.replace("valores", "numeros").replace("limite", "teto")
              .replace("total", "soma").replace("1000", "500")
        + "  }\n"
        + "  public int getOutro() { return 7; }\n}\n");
    var result = new JavaSourceAnalyzer().analyze(root);
    var groups = new DuplicationDetector().detect(result.getMethods());
    assertEquals(1, groups.size(), groups.toString());
    assertEquals(2, groups.get(0).getLocations().size());
    assertTrue(groups.get(0).getLocations().toString().contains("CalculadoraA"));
    assertTrue(groups.get(0).getLocations().toString().contains("CalculadoraB"));
  }

  @Test
  void advisorFlagsHotspotsDuplicatesAndDeadCode() throws IOException {
    StringBuilder big = new StringBuilder("public class Grande {\n");
    big.append("  public int complexo(int x) {\n");
    for (int i = 0; i < 20; i++) {
      big.append("    if (x == ").append(i).append(") { x += ").append(i).append("; }\n");
    }
    big.append("    return x;\n  }\n  private void morto() {}\n}\n");
    var result = analyze("Grande.java", big.toString());
    var dead = new DeadCodeDetector().detect(result.getMethods(), result.getCalls());
    var suggestions = new RefactoringAdvisor().advise(result.getTypes(), result.getMethods(),
        dead, List.of(), result.getTypeDependencies());
    var kinds = suggestions.stream().map(RefactoringAdvisor.Suggestion::getKind).toList();
    assertTrue(kinds.contains("extrair-metodo"), kinds.toString());
    assertTrue(kinds.contains("remover-codigo-morto"), kinds.toString());
    assertEquals("high", suggestions.get(0).getSeverity());
  }

  @Test
  void debtScoreIsBoundedAndMonotonic() {
    assertEquals(0, DebtScore.compute(0, 0, 0, 0, 0, 0));
    double low = DebtScore.compute(2, 5, 0, 10, 0, 5);
    double high = DebtScore.compute(12, 60, 8, 10, 4, 5);
    assertTrue(low < high);
    assertTrue(high <= 100);
    assertTrue(DebtScore.compute(1000, 1000, 100, 100, 100, 1) <= 100);
  }
}
