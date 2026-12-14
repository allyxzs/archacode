package dev.archacode.api.analysis;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BytecodeScannerTest {

  @TempDir Path root;

  @Test
  void scansCompiledClassesAndInternalDependencies() throws IOException {
    Path src = root.resolve("src/com/acme");
    Files.createDirectories(src);
    Files.writeString(src.resolve("Repositorio.java"),
        "package com.acme; public class Repositorio { public int salvar(int x) { return x; } }");
    Files.writeString(src.resolve("Servico.java"), """
        package com.acme;
        import java.util.List;
        public class Servico {
          private final Repositorio repo = new Repositorio();
          public List<Integer> processar(int x) { return List.of(repo.salvar(x)); }
        }
        """);
    Path classes = root.resolve("target/classes");
    Files.createDirectories(classes);
    var compiler = ToolProvider.getSystemJavaCompiler();
    int rc = compiler.run(null, null, null,
        "-d", classes.toString(),
        src.resolve("Repositorio.java").toString(),
        src.resolve("Servico.java").toString());
    assertEquals(0, rc);

    var result = new BytecodeScanner().scan(root);
    assertEquals(2, result.getClassesScanned());
    assertTrue(result.getDependencies().stream().anyMatch(d ->
        d.source().equals("com.acme.Servico") && d.target().equals("com.acme.Repositorio")),
        result.getDependencies().toString());
    assertTrue(result.getExternalReferences() > 0);
  }

  @Test
  void emptyProjectScansZeroClasses() throws IOException {
    var result = new BytecodeScanner().scan(root);
    assertEquals(0, result.getClassesScanned());
    assertEquals(List.of(), result.getDependencies());
  }

  @Test
  void corruptClassFileIsReportedNotFatal() throws IOException {
    Files.write(root.resolve("Quebrado.class"), new byte[] {1, 2, 3});
    var result = new BytecodeScanner().scan(root);
    assertEquals(0, result.getClassesScanned());
    assertEquals(1, result.getFailures().size());
  }
}
