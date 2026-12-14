package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Tipo Java (classe, interface, enum, record ou anotação) de um projeto. */
@Node("Type")
public class TypeEntity {
  @Id private String id;
  private String localId;
  private String fqcn;
  private String simpleName;
  private String kind;
  private String packageName;
  private int complexity;
  private int lineCount;
  private String sourcePath;
  private int methodCount;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getLocalId() { return localId; }
  public void setLocalId(String localId) { this.localId = localId; }
  public String getFqcn() { return fqcn; }
  public void setFqcn(String fqcn) { this.fqcn = fqcn; }
  public String getSimpleName() { return simpleName; }
  public void setSimpleName(String simpleName) { this.simpleName = simpleName; }
  public String getKind() { return kind; }
  public void setKind(String kind) { this.kind = kind; }
  public String getPackageName() { return packageName; }
  public void setPackageName(String packageName) { this.packageName = packageName; }
  public int getComplexity() { return complexity; }
  public void setComplexity(int complexity) { this.complexity = complexity; }
  public int getLineCount() { return lineCount; }
  public void setLineCount(int lineCount) { this.lineCount = lineCount; }
  public String getSourcePath() { return sourcePath; }
  public void setSourcePath(String sourcePath) { this.sourcePath = sourcePath; }
  public int getMethodCount() { return methodCount; }
  public void setMethodCount(int methodCount) { this.methodCount = methodCount; }
}
