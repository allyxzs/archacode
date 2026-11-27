package dev.archacode.api.graph;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

/** Acesso direto ao Neo4j para consultas do grafo arquitetural. */
@Repository
public class GraphRepository {

  private final Neo4jClient neo4jClient;

  public GraphRepository(Neo4jClient neo4jClient) {
    this.neo4jClient = neo4jClient;
  }

  /** Cria o nó de projeto, se necessário. */
  public void upsertProject(String id, String name, String rootPath) {
    neo4jClient.query(
        "MERGE (p:Project {id: $id}) SET p.name = $name, p.rootPath = $rootPath")
        .bind(id).to("id")
        .bind(name).to("name")
        .bind(rootPath).to("rootPath")
        .run();
  }

  /** Registra um pacote do projeto. */
  public void upsertPackage(String projectId, String name) {
    neo4jClient.query(
        "MERGE (p:Package {name: $name}) "
        + "MERGE (proj:Project {id: $projectId}) "
        + "MERGE (proj)-[:CONTAINS]->(p)")
        .bind(projectId).to("projectId")
        .bind(name).to("name")
        .run();
  }

  /** Registra um tipo com métricas básicas. */
  public void upsertType(String projectId, String id, String fqcn, String simpleName,
      String kind, int complexity, int lineCount, String packageName) {
    neo4jClient.query(
        "MERGE (t:Type {id: $id}) "
        + "SET t.fqcn = $fqcn, t.simpleName = $simpleName, t.kind = $kind, "
        + "t.complexity = $complexity, t.lineCount = $lineCount "
        + "MERGE (pkg:Package {name: $packageName}) "
        + "MERGE (pkg)-[:DECLARES]->(t) "
        + "MERGE (p:Project {id: $projectId}) "
        + "MERGE (p)-[:HAS_TYPE]->(t)")
        .bind(projectId).to("projectId")
        .bind(id).to("id")
        .bind(fqcn).to("fqcn")
        .bind(simpleName).to("simpleName")
        .bind(kind).to("kind")
        .bind(complexity).to("complexity")
        .bind(lineCount).to("lineCount")
        .bind(packageName).to("packageName")
        .run();
  }

  /** Registra um método de um tipo. */
  public void upsertMethod(String typeId, String methodId, String signature,
      int complexity, boolean potentiallyDead) {
    neo4jClient.query(
        "MERGE (m:Method {id: $methodId}) "
        + "SET m.signature = $signature, m.complexity = $complexity, "
        + "m.potentiallyDead = $dead "
        + "MERGE (t:Type {id: $typeId}) "
        + "MERGE (t)-[:DECLARES]->(m)")
        .bind(typeId).to("typeId")
        .bind(methodId).to("methodId")
        .bind(signature).to("signature")
        .bind(complexity).to("complexity")
        .bind(potentiallyDead).to("dead")
        .run();
  }

  /** Registra uma aresta de chamada entre métodos. */
  public void upsertCall(String callerId, String calleeId) {
    neo4jClient.query(
        "MATCH (a:Method {id: $caller}), (b:Method {id: $callee}) "
        + "MERGE (a)-[:CALLS]->(b)")
        .bind(callerId).to("caller")
        .bind(calleeId).to("callee")
        .run();
  }

  /** Registra dependência entre pacotes. */
  public void upsertPackageDependency(String from, String to) {
    neo4jClient.query(
        "MERGE (a:Package {name: $from}) MERGE (b:Package {name: $to}) "
        + "MERGE (a)-[:DEPENDS_ON]->(b)")
        .bind(from).to("from")
        .bind(to).to("to")
        .run();
  }

  /** Retorna nós e arestas do grafo arquitetural para visualização. */
  public Map<String, Object> getGraphSnapshot(String projectId) {
    Collection<Map<String, Object>> nodeRows = neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(t:Type) "
        + "RETURN t.id AS id, t.fqcn AS fqcn, t.simpleName AS name, "
        + "t.kind AS kind, t.complexity AS complexity, t.lineCount AS lineCount")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all();

    Collection<Map<String, Object>> edgeRows = neo4jClient.query(
        "MATCH (:Project {id: $id})-[:HAS_TYPE]->(a:Type)-[:DECLARES]->(:Method)"
        + "-[:CALLS]->(:Method)<-[:DECLARES]-(b:Type) "
        + "RETURN DISTINCT a.id AS source, b.id AS target")
        .bind(projectId).to("id")
        .fetchAs(Map.class)
        .all();

    Map<String, Object> snapshot = new HashMap<>();
    snapshot.put("nodes", new ArrayList<>(nodeRows));
    snapshot.put("edges", new ArrayList<>(edgeRows));
    return snapshot;
  }
}
