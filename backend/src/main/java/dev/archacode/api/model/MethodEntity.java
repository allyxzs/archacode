package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Método ou construtor de um tipo. */
@Node("Method")
public class MethodEntity {
  @Id private String id;
  private String localId;
  private String name;
  private String signature;
  private int complexity;
  private int lineCount;
  private String visibility;
  private boolean entryPoint;
  private boolean potentiallyDead;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getLocalId() { return localId; }
  public void setLocalId(String localId) { this.localId = localId; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getSignature() { return signature; }
  public void setSignature(String signature) { this.signature = signature; }
  public int getComplexity() { return complexity; }
  public void setComplexity(int complexity) { this.complexity = complexity; }
  public int getLineCount() { return lineCount; }
  public void setLineCount(int lineCount) { this.lineCount = lineCount; }
  public String getVisibility() { return visibility; }
  public void setVisibility(String visibility) { this.visibility = visibility; }
  public boolean isEntryPoint() { return entryPoint; }
  public void setEntryPoint(boolean entryPoint) { this.entryPoint = entryPoint; }
  public boolean isPotentiallyDead() { return potentiallyDead; }
  public void setPotentiallyDead(boolean potentiallyDead) { this.potentiallyDead = potentiallyDead; }
}
