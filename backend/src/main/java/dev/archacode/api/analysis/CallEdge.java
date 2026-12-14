package dev.archacode.api.analysis;

/** Aresta de chamada resolvida entre dois métodos do projeto. */
public class CallEdge {
  private final String source;
  private final String target;
  private int count;

  public CallEdge(String source, String target) {
    this.source = source;
    this.target = target;
    this.count = 1;
  }

  public void increment() { count++; }
  public String getSource() { return source; }
  public String getTarget() { return target; }
  public int getCount() { return count; }
}
