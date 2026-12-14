package dev.archacode.api.web;

import dev.archacode.api.analysis.AnalysisEngine;
import dev.archacode.api.analysis.AnalysisEngine.EngineResult;
import dev.archacode.api.analysis.AnalysisPresenter;
import dev.archacode.api.graph.GraphRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inicia a escavação de um projeto Java a partir de um caminho local.
 * O id do projeto é determinístico (slug + hash do caminho canônico), então
 * reanalisar o mesmo projeto atualiza o mesmo grafo em vez de acumular cópias.
 */
@RestController
@RequestMapping("/api/analyze")
public class AnalyzeController {

  private final AnalysisEngine engine;
  private final GraphRepository graph;

  public AnalyzeController(AnalysisEngine engine, GraphRepository graph) {
    this.engine = engine;
    this.graph = graph;
  }

  @PostMapping
  public ResponseEntity<Map<String, Object>> analyze(
      @RequestBody(required = false) Map<String, String> body) throws IOException {
    String rootPath = body == null ? null : body.get("rootPath");
    if (rootPath == null || rootPath.isBlank()) {
      return ResponseEntity.badRequest().body(Map.of("error", "rootPath é obrigatório"));
    }
    Path root = Path.of(rootPath.trim()).toAbsolutePath().normalize();
    if (!Files.isDirectory(root)) {
      return ResponseEntity.badRequest().body(Map.of("error", "diretório não encontrado: " + root));
    }
    String projectName = root.getFileName() == null
        ? root.toString()
        : root.getFileName().toString();
    String projectId = projectIdFor(root, projectName);

    EngineResult result = engine.analyze(root);
    graph.replaceProject(projectId, projectName, root.toString(), result);

    Map<String, Object> response =
        AnalysisPresenter.toResponse(projectId, projectName, root.toString(), result);
    Map<String, Object> snapshot = graph.getGraphSnapshot(projectId);
    if (snapshot != null) {
      response.put("graph", snapshot);
    }
    return ResponseEntity.ok(response);
  }

  public static String projectIdFor(Path root, String projectName) {
    String slug = projectName.toLowerCase()
        .replaceAll("[^a-z0-9]+", "-")
        .replaceAll("^-+|-+$", "");
    if (slug.isBlank()) {
      slug = "projeto";
    }
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest(root.toString().getBytes(StandardCharsets.UTF_8));
      return slug + "-" + HexFormat.of().formatHex(digest).substring(0, 10);
    } catch (NoSuchAlgorithmException e) {
      return slug + "-" + Integer.toHexString(root.toString().hashCode());
    }
  }
}
