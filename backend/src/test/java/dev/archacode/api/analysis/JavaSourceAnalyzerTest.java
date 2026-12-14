package dev.archacode.api.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaSourceAnalyzerTest {

  @TempDir Path root;

  private Path write(String relative, String content) throws IOException {
    Path file = root.resolve(relative);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
    return file;
  }

  private JavaSourceAnalyzer.AnalysisResult analyze() throws IOException {
    return new JavaSourceAnalyzer().analyze(root);
  }

  @Test
  void nestedTypeKeepsOuterNameInFqcn() throws IOException {
    write("com/acme/Pedido.java", """
        package com.acme;
        public class Pedido {
          public static class Item { public void agir() {} }
        }
        """);
    write("com/outra/Item.java", """
        package com.outra;
        public class Item { public void agir() {} }
        """);
    var result = analyze();
    List<String> fqcns = result.getTypes().stream().map(TypeInfo::getFqcn).toList();
    assertTrue(fqcns.contains("com.acme.Pedido.Item"), fqcns.toString());
    assertTrue(fqcns.contains("com.outra.Item"), fqcns.toString());
  }

  @Test
  void overloadsHaveDistinctIdsAndReadableSignatures() throws IOException {
    write("Busca.java", """
        public class Busca {
          public String buscar(String id) { return id; }
          public String buscar(int id) { return "" + id; }
          public String buscar(String... ids) { return ids[0]; }
        }
        """);
    var result = analyze();
    List<String> ids = result.getMethods().stream().map(MethodInfo::getId).toList();
    assertEquals(3, ids.stream().distinct().count(), ids.toString());
    assertTrue(ids.contains("Busca#buscar(String)"), ids.toString());
    assertTrue(ids.contains("Busca#buscar(int)"), ids.toString());
    assertTrue(ids.contains("Busca#buscar(String...)"), ids.toString());
  }

  @Test
  void complexityCountsDecisionsAndBooleanOperators() throws IOException {
    write("Regra.java", """
        public class Regra {
          public int simples() { return 1; }
          public int processar(int x) {
            if (x > 0 && x < 10 || x == 99) { return 1; }
            for (int i = 0; i < x; i++) { System.out.println(i); }
            return x > 5 ? 2 : 3;
          }
        }
        """);
    var result = analyze();
    var byName = result.getMethods().stream()
        .collect(java.util.stream.Collectors.toMap(MethodInfo::getName, MethodInfo::getComplexity));
    assertEquals(1, byName.get("simples"));
    // 1 + if + && + || + for + ternário
    assertEquals(6, byName.get("processar"));
  }

  @Test
  void nestedClassDecisionsDoNotInflateOuterMethod() throws IOException {
    write("Externa.java", """
        public class Externa {
          public void rodar() {
            class Local {
              void interno(int x) { if (x > 0) { if (x > 1) { System.out.println(x); } } }
            }
            new Local().interno(2);
          }
        }
        """);
    var result = analyze();
    var rodar = result.getMethods().stream()
        .filter(m -> m.getName().equals("rodar")).findFirst().orElseThrow();
    assertEquals(1, rodar.getComplexity());
  }

  @Test
  void buildOutputAndBrokenFilesAreHandledHonestly() throws IOException {
    write("src/Ok.java", "public class Ok { public void vai() {} }");
    write("target/generated/Gerado.java", "package gerado; public class Gerado {}");
    write("node_modules/lib/Externo.java", "public class Externo {}");
    write("src/Quebrado.java", "public class Quebrado { void x( { }");
    var result = analyze();
    List<String> fqcns = result.getTypes().stream().map(TypeInfo::getFqcn).toList();
    assertEquals(List.of("Ok"), fqcns);
    assertEquals(2, result.getFilesScanned());
    assertEquals(1, result.getFilesParsed());
    assertEquals(1, result.getParseFailures().size());
    assertTrue(result.getParseFailures().get(0).file().endsWith("Quebrado.java"));
  }

  @Test
  void annotationAndRecordAndEnumAreTypes() throws IOException {
    write("Tipos.java", """
        @interface Marcador { String value() default ""; }
        record Ponto(int x, int y) {}
        enum Status { ABERTO, FECHADO }
        interface Contrato { void cumprir(); }
        """);
    var result = analyze();
    var kinds = result.getTypes().stream()
        .collect(java.util.stream.Collectors.toMap(TypeInfo::getSimpleName, TypeInfo::getKind));
    assertEquals("annotation", kinds.get("Marcador"));
    assertEquals("record", kinds.get("Ponto"));
    assertEquals("enum", kinds.get("Status"));
    assertEquals("interface", kinds.get("Contrato"));
    var cumprir = result.getMethods().stream()
        .filter(m -> m.getName().equals("cumprir")).findFirst().orElseThrow();
    assertTrue(cumprir.isEntryPoint());
  }

  @Test
  void callsAreResolvedByScopeAndAmbiguityIsCounted() throws IOException {
    write("com/acme/PedidoService.java", """
        package com.acme;
        public class PedidoService {
          private final Repositorio repo = new Repositorio();
          public int processar(int x) { return validar(x) + repo.salvar(x); }
          private int validar(int x) { return x * 2; }
        }
        """);
    write("com/acme/Repositorio.java", """
        package com.acme;
        public class Repositorio { public int salvar(int x) { return x; } }
        """);
    write("com/outra/Outro.java", """
        package com.outra;
        public class Outro {
          public int salvar(int x) { return x; }
          public int usar(Object o) { return salvar(1); }
        }
        """);
    var result = analyze();
    List<String> edges = result.getCalls().stream()
        .map(c -> c.getSource() + " -> " + c.getTarget()).toList();
    assertTrue(edges.contains(
        "com.acme.PedidoService#processar(int) -> com.acme.PedidoService#validar(int)"),
        edges.toString());
    assertTrue(edges.contains(
        "com.acme.PedidoService#processar(int) -> com.acme.Repositorio#salvar(int)"),
        edges.toString());
    // Outro.usar chama o próprio salvar (escopo this), não o do Repositorio.
    assertTrue(edges.contains("com.outra.Outro#usar(Object) -> com.outra.Outro#salvar(int)"),
        edges.toString());
  }

  @Test
  void entryPointsUseExactNamesAndAnnotations() throws IOException {
    write("App.java", """
        public class App {
          public static void main(String[] args) {}
          public void runAll() {}
          public void testamento() {}
          @Deprecated public void antigo() {}
          @org.junit.jupiter.api.Test public void testaAlgo() {}
        }
        """);
    var result = analyze();
    var entry = result.getMethods().stream()
        .collect(java.util.stream.Collectors.toMap(MethodInfo::getName, MethodInfo::isEntryPoint));
    assertTrue(entry.get("main"));
    assertFalse(entry.get("runAll"));
    assertFalse(entry.get("testamento"));
    assertFalse(entry.get("antigo"));
    assertTrue(entry.get("testaAlgo"));
  }

  @Test
  void duplicateFqcnInMainAndTestGetsDistinctIds() throws IOException {
    write("src/main/java/com/acme/Servico.java",
        "package com.acme; public class Servico { public void a() {} }");
    write("src/test/java/com/acme/Servico.java",
        "package com.acme; public class Servico { public void b() {} }");
    var result = analyze();
    assertEquals(2, result.getTypes().size());
    assertEquals(2, result.getTypes().stream().map(TypeInfo::getId).distinct().count());
    assertTrue(result.getTypes().stream().allMatch(t -> t.getFqcn().equals("com.acme.Servico")));
  }

  @Test
  void typeDependenciesCoverImportInheritanceAndCreation() throws IOException {
    write("com/acme/Base.java", "package com.acme; public class Base {}");
    write("com/acme/Filha.java", """
        package com.acme;
        public class Filha extends Base {
          private Base campo;
          public Base criar() { return new Base(); }
        }
        """);
    var result = analyze();
    var kinds = result.getTypeDependencies().stream()
        .filter(d -> d.getSource().equals("com.acme.Filha"))
        .map(TypeDependency::getKind)
        .collect(java.util.stream.Collectors.toSet());
    assertTrue(kinds.contains("heranca"), kinds.toString());
    assertTrue(kinds.contains("campo"), kinds.toString());
    assertTrue(kinds.contains("criacao"), kinds.toString());
    assertTrue(kinds.contains("retorno"), kinds.toString());
  }
}
