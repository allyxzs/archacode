package dev.archacode.api.analysis;

/** Modelo de um método extraído da análise estática. */
public class MethodInfo {
  private final String id;
  private final String typeFqcn;
  private final String signature;
  private final int complexity;

  public MethodInfo(String id, String typeFqcn, String signature, int complexity) {
    this.id = id;
    this.typeFqcn = typeFqcn;
    this.signature = signature;
    this.complexity = complexity;
  }

  public String getId() { return id; }
  public String getTypeFqcn() { return typeFqcn; }
  public String getSignature() { return signature; }
  public int getComplexity() { return complexity; }
}
