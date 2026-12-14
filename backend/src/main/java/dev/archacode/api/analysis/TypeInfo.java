package dev.archacode.api.analysis;

/** Modelo de um tipo extraído da análise estática. */
public class TypeInfo {
  private final String id;
  private final String fqcn;
  private final String simpleName;
  private final String kind;
  private final String packageName;
  private final int complexity;
  private final int lineCount;
  private final String sourcePath;
  private final int methodCount;

  public TypeInfo(String id, String fqcn, String simpleName, String kind,
      String packageName, int complexity, int lineCount, String sourcePath, int methodCount) {
    this.id = id;
    this.fqcn = fqcn;
    this.simpleName = simpleName;
    this.kind = kind;
    this.packageName = packageName;
    this.complexity = complexity;
    this.lineCount = lineCount;
    this.sourcePath = sourcePath;
    this.methodCount = methodCount;
  }

  public String getId() { return id; }
  public String getFqcn() { return fqcn; }
  public String getSimpleName() { return simpleName; }
  public String getKind() { return kind; }
  public String getPackageName() { return packageName; }
  public int getComplexity() { return complexity; }
  public int getLineCount() { return lineCount; }
  public String getSourcePath() { return sourcePath; }
  public int getMethodCount() { return methodCount; }
}
