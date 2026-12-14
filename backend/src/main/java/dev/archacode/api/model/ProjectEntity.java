package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Projeto escavado, com o resumo da última análise. */
@Node("Project")
public class ProjectEntity {
  @Id private String id;
  private String name;
  private String rootPath;
  private int typeCount;
  private int methodCount;
  private int deadMethodCount;
  private int duplicateGroups;
  private double averageComplexity;
  private int maxComplexity;
  private double debtScore;
  private String analyzedAt;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getName() { return name; }
  public void setName(String name) { this.name = name; }
  public String getRootPath() { return rootPath; }
  public void setRootPath(String rootPath) { this.rootPath = rootPath; }
  public int getTypeCount() { return typeCount; }
  public void setTypeCount(int typeCount) { this.typeCount = typeCount; }
  public int getMethodCount() { return methodCount; }
  public void setMethodCount(int methodCount) { this.methodCount = methodCount; }
  public int getDeadMethodCount() { return deadMethodCount; }
  public void setDeadMethodCount(int deadMethodCount) { this.deadMethodCount = deadMethodCount; }
  public int getDuplicateGroups() { return duplicateGroups; }
  public void setDuplicateGroups(int duplicateGroups) { this.duplicateGroups = duplicateGroups; }
  public double getAverageComplexity() { return averageComplexity; }
  public void setAverageComplexity(double averageComplexity) {
    this.averageComplexity = averageComplexity;
  }
  public int getMaxComplexity() { return maxComplexity; }
  public void setMaxComplexity(int maxComplexity) { this.maxComplexity = maxComplexity; }
  public double getDebtScore() { return debtScore; }
  public void setDebtScore(double debtScore) { this.debtScore = debtScore; }
  public String getAnalyzedAt() { return analyzedAt; }
  public void setAnalyzedAt(String analyzedAt) { this.analyzedAt = analyzedAt; }
}
