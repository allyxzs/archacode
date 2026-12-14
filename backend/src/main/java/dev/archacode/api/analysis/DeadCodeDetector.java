package dev.archacode.api.analysis;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Código potencialmente morto por alcançabilidade: um método é suspeito quando
 * nenhum caminho de chamadas a partir de um ponto de entrada (main, handlers
 * anotados, contratos de interface, construtores) chega até ele. Recursão
 * sozinha não salva. Método público pode ser API/reflexão — confiança média;
 * privado inalcançável — confiança alta.
 */
@Component
public class DeadCodeDetector {

  /** Método suspeito, com confiança e motivo legíveis. */
  public record DeadMethod(String id, String typeFqcn, String signature,
      String visibility, String confidence, String reason) {}

  public List<DeadMethod> detect(List<MethodInfo> methods, List<CallEdge> calls) {
    Map<String, List<String>> adjacency = new HashMap<>();
    for (CallEdge call : calls) {
      adjacency.computeIfAbsent(call.getSource(), k -> new ArrayList<>()).add(call.getTarget());
    }
    Set<String> reachable = new HashSet<>();
    Queue<String> queue = new ArrayDeque<>();
    boolean hasEntryPoints = methods.stream().anyMatch(MethodInfo::isEntryPoint);
    for (MethodInfo m : methods) {
      // Biblioteca sem main/handlers: a superfície pública é a raiz, senão
      // tudo pareceria morto. Com entry points, público inalcançável é suspeito.
      boolean root = m.isEntryPoint()
          || (!hasEntryPoints && "public".equals(m.getVisibility()));
      if (root && reachable.add(m.getId())) {
        queue.add(m.getId());
      }
    }
    while (!queue.isEmpty()) {
      String current = queue.poll();
      for (String next : adjacency.getOrDefault(current, List.of())) {
        if (reachable.add(next)) {
          queue.add(next);
        }
      }
    }
    List<DeadMethod> dead = new ArrayList<>();
    for (MethodInfo m : methods) {
      if (reachable.contains(m.getId())) {
        continue;
      }
      boolean priv = "private".equals(m.getVisibility());
      dead.add(new DeadMethod(m.getId(), m.getTypeFqcn(), m.getSignature(), m.getVisibility(),
          priv ? "alta" : "media",
          priv
              ? "método privado sem caminho de chamadas desde um ponto de entrada"
              : "sem caminho de chamadas desde um ponto de entrada; confirme API pública, "
                  + "reflexão ou framework antes de remover"));
    }
    dead.sort(Comparator.comparing(DeadMethod::confidence).reversed()
        .thenComparing(DeadMethod::id));
    return dead;
  }
}
