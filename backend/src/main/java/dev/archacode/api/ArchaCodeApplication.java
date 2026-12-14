package dev.archacode.api;

import dev.archacode.api.analysis.AnalysisEngine;
import dev.archacode.api.analysis.AnalysisPresenter;
import dev.archacode.api.analysis.BytecodeScanner;
import dev.archacode.api.analysis.DeadCodeDetector;
import dev.archacode.api.analysis.DuplicationDetector;
import dev.archacode.api.analysis.JavaSourceAnalyzer;
import dev.archacode.api.analysis.RefactoringAdvisor;
import dev.archacode.api.web.AnalyzeController;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Ponto de entrada do ArchaCode.
 *
 * <p>Sem argumentos sobe a API (exige Neo4j). Com {@code --analyze <caminho>}
 * roda a escavação em modo CLI, sem Spring e sem banco, imprimindo o mesmo
 * JSON da API — útil em CI e para conferir um projeto rapidamente.
 */
@SpringBootApplication
public class ArchaCodeApplication {

  public static void main(String[] args) throws Exception {
    if (args.length >= 2 && args[0].equals("--analyze")) {
      System.exit(runCli(Path.of(args[1])));
    }
    SpringApplication.run(ArchaCodeApplication.class, args);
  }

  static int runCli(Path rootPath) throws Exception {
    Path root = rootPath.toAbsolutePath().normalize();
    if (!Files.isDirectory(root)) {
      System.err.println("diretório não encontrado: " + root);
      return 2;
    }
    AnalysisEngine engine = new AnalysisEngine(
        new JavaSourceAnalyzer(), new BytecodeScanner(), new DeadCodeDetector(),
        new DuplicationDetector(), new RefactoringAdvisor());
    var result = engine.analyze(root);
    String name = root.getFileName() == null ? root.toString() : root.getFileName().toString();
    Map<String, Object> response = AnalysisPresenter.toResponse(
        AnalyzeController.projectIdFor(root, name), name, root.toString(), result);
    var mapper = new com.fasterxml.jackson.databind.ObjectMapper()
        .enable(com.fasterxml.jackson.databind.SerializationFeature.INDENT_OUTPUT);
    var out = new java.io.PrintStream(System.out, true, java.nio.charset.StandardCharsets.UTF_8);
    out.println(mapper.writeValueAsString(response));
    return 0;
  }
}
