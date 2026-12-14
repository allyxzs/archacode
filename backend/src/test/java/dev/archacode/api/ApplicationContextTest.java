package dev.archacode.api;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import dev.archacode.api.analysis.AnalysisEngine;
import dev.archacode.api.graph.GraphRepository;
import dev.archacode.api.web.AnalyzeController;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * O contexto precisa subir (antes faltavam @Component nos analisadores e a
 * aplicação nem compilava). O driver Neo4j é preguiçoso: não conecta no boot.
 */
@SpringBootTest(properties = {
    "spring.neo4j.uri=bolt://localhost:7687",
    "spring.neo4j.authentication.username=neo4j",
    "spring.neo4j.authentication.password=archacode-dev"
})
class ApplicationContextTest {

  @Autowired AnalysisEngine engine;
  @Autowired GraphRepository graph;
  @Autowired AnalyzeController analyzeController;

  @Test
  void contextLoadsWithAllBeans() {
    assertNotNull(engine);
    assertNotNull(graph);
    assertNotNull(analyzeController);
  }
}
