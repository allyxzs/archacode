package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Método de um tipo. */
@Node("Method")
public class MethodEntity {
  @Id private String id;
  private String signature;
  private int complexity;
  private boolean potentiallyDead;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getSignature() { return signature; }
  public void setSignature(String signature) { this.signature = signature; }
  public int getComplexity() { return complexity; }
  public void setComplexity(int complexity) { this.complexity = complexity; }
  public boolean isPotentiallyDead() { return potentiallyDead; }
  public void setPotentiallyDead(boolean potentiallyDead) { this.potentiallyDead = potentiallyDead; }
}
