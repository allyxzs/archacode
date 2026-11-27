package dev.archacode.api.web;

import dev.archacode.api.graph.GraphRepository;
import java.util.Map;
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

  /** Retorna o snapshot de nós e arestas para um projeto. */
  @GetMapping("/{projectId}")
  public Map<String, Object> getGraph(@PathVariable String projectId) {
    return graph.getGraphSnapshot(projectId);
  }
}
