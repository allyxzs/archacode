package dev.archacode.api.analysis;

/** Dependência entre tipos do projeto (import, herança, campo, criação, chamada...). */
public class TypeDependency {
  private final String source;
  private final String target;
  private final String kind;
  private int count;

  public TypeDependency(String source, String target, String kind) {
    this.source = source;
    this.target = target;
    this.kind = kind;
    this.count = 1;
  }

  public void increment() { count++; }
  public String getSource() { return source; }
  public String getTarget() { return target; }
  public String getKind() { return kind; }
  public int getCount() { return count; }
}
