package dev.archacode.api.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;

/** Tipo Java (classe, interface, enum ou record). */
@Node("Type")
public class TypeEntity {
  @Id private String id;
  private String fqcn;
  private String simpleName;
  private String kind;
  private int complexity;
  private int lineCount;

  public String getId() { return id; }
  public void setId(String id) { this.id = id; }
  public String getFqcn() { return fqcn; }
  public void setFqcn(String fqcn) { this.fqcn = fqcn; }
  public String getSimpleName() { return simpleName; }
  public void setSimpleName(String simpleName) { this.simpleName = simpleName; }
  public String getKind() { return kind; }
  public void setKind(String kind) { this.kind = kind; }
  public int getComplexity() { return complexity; }
  public void setComplexity(int complexity) { this.complexity = complexity; }
  public int getLineCount() { return lineCount; }
  public void setLineCount(int lineCount) { this.lineCount = lineCount; }
}
