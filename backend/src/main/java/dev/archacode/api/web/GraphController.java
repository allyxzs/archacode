package dev.archacode.api.web;

import dev.archacode.api.graph.GraphRepository;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Consultas do grafo para a visualização. */
@RestController
@RequestMapping("/api/graph")
public class GraphController {

  private final GraphRepository graph;

  public GraphController(GraphRepository graph) {
    this.graph = graph;
  }

  /** Retorna o snapshot de nós e arestas, ou 404 se o projeto nunca foi escavado. */
  @GetMapping("/{projectId}")
  public ResponseEntity<Map<String, Object>> getGraph(@PathVariable String projectId) {
    Map<String, Object> snapshot = graph.getGraphSnapshot(projectId);
    if (snapshot == null) {
      return ResponseEntity.status(404)
          .body(Map.of("error", "projeto não encontrado: " + projectId));
    }
    return ResponseEntity.ok(snapshot);
  }
}
