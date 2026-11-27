package dev.archacode.api.analysis;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Heurística de código morto: um método é considerado potencialmente morto
 * quando nenhum outro método conhecido o chama e seu nome não é ponto de
 * entrada comum (main, construtores de framework, testes).
 */
public class DeadCodeDetector {

  private static final Set<String> ENTRY_POINT_NAMES = Set.of(
      "main", "run", "call", "apply", "accept", "test", "onApplicationEvent");

  public List<String> detect(List<MethodInfo> methods, List<CallEdge> calls) {
    Set<String> called = calls.stream()
        .map(CallEdge::getTarget)
        .collect(Collectors.toSet());

    List<String> dead = new ArrayList<>();
    for (MethodInfo m : methods) {
      if (called.contains(m.getId())) {
        continue;
      }
      String name = m.getSignature();
      boolean looksLikeEntry = ENTRY_POINT_NAMES.stream().anyMatch(name::startsWith);
      if (!looksLikeEntry) {
        dead.add(m.getId());
      }
    }
    return dead;
  }

  /** Modelo simples de aresta de chamada entre métodos. */
  public static class CallEdge {
    private final String source;
    private final String target;

    public CallEdge(String source, String target) {
      this.source = source;
      this.target = target;
    }

    public String getSource() { return source; }
    public String getTarget() { return target; }
  }
}
