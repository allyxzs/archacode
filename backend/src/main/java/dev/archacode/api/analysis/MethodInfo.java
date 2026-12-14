package dev.archacode.api.analysis;

/** Modelo de um método (ou construtor) extraído da análise estática. */
public class MethodInfo {
  private final String id;
  private final String typeId;
  private final String typeFqcn;
  private final String name;
  private final String signature;
  private final int complexity;
  private final int lineCount;
  private final String visibility;
  private final boolean entryPoint;
  private final String entryReason;
  private final String fingerprint;
  private final int statementCount;
  private final int tokenCount;

  public MethodInfo(String id, String typeId, String typeFqcn, String name, String signature,
      int complexity, int lineCount, String visibility, boolean entryPoint, String entryReason,
      String fingerprint, int statementCount, int tokenCount) {
    this.id = id;
    this.typeId = typeId;
    this.typeFqcn = typeFqcn;
    this.name = name;
    this.signature = signature;
    this.complexity = complexity;
    this.lineCount = lineCount;
    this.visibility = visibility;
    this.entryPoint = entryPoint;
    this.entryReason = entryReason;
    this.fingerprint = fingerprint;
    this.statementCount = statementCount;
    this.tokenCount = tokenCount;
  }

  public String getId() { return id; }
  public String getTypeId() { return typeId; }
  public String getTypeFqcn() { return typeFqcn; }
  public String getName() { return name; }
  public String getSignature() { return signature; }
  public int getComplexity() { return complexity; }
  public int getLineCount() { return lineCount; }
  public String getVisibility() { return visibility; }
  public boolean isEntryPoint() { return entryPoint; }
  public String getEntryReason() { return entryReason; }
  public String getFingerprint() { return fingerprint; }
  public int getStatementCount() { return statementCount; }
  public int getTokenCount() { return tokenCount; }
}
