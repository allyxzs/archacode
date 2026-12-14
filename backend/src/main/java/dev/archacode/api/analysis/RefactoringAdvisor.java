package dev.archacode.api.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Sugestões de refatoração a partir das métricas: cada regra traduz um sinal
 * (complexidade, tamanho, acoplamento, duplicação, código morto) em ação,
 * com severidade para ordenação.
 */
@Component
public class RefactoringAdvisor {

  public static class Suggestion {
    private final String target;
    private final String kind;
    private final String severity;
    private final String message;

    public Suggestion(String target, String kind, String severity, String message) {
      this.target = target;
      this.kind = kind;
      this.severity = severity;
      this.message = message;
    }

    public String getTarget() { return target; }
    public String getKind() { return kind; }
    public String getSeverity() { return severity; }
    public String getMessage() { return message; }
  }

  public List<Suggestion> advise(List<TypeInfo> types, List<MethodInfo> methods,
      List<DeadCodeDetector.DeadMethod> deadMethods,
      List<DuplicationDetector.DuplicateGroup> duplicates,
      List<TypeDependency> dependencies) {
    List<Suggestion> suggestions = new ArrayList<>();
    Map<String, Integer> fanOut = new HashMap<>();
    for (TypeDependency dep : dependencies) {
      fanOut.merge(dep.getSource(), 1, Integer::sum);
    }
    for (TypeInfo t : types) {
      if (t.getComplexity() > 30) {
        suggestions.add(new Suggestion(t.getFqcn(), "extrair-classe", "high",
            "Complexidade total " + t.getComplexity() + " em " + t.getMethodCount()
                + " métodos. Considere extrair responsabilidades."));
      }
      if (t.getLineCount() > 300) {
        suggestions.add(new Suggestion(t.getFqcn(), "reduzir-classe", "med",
            "Tipo extenso (" + t.getLineCount() + " linhas). Avalie dividir em unidades menores."));
      }
      int out = fanOut.getOrDefault(t.getId(), 0);
      if (out > 12) {
        suggestions.add(new Suggestion(t.getFqcn(), "acoplamento", "med",
            "Depende de " + out + " tipos do projeto. Verifique se o pacote não virou um ímã."));
      }
    }
    for (MethodInfo m : methods) {
      if (m.getComplexity() > 15) {
        suggestions.add(new Suggestion(m.getId(), "extrair-metodo", "high",
            "Complexidade ciclomática " + m.getComplexity() + " em " + m.getSignature()
                + ". Fatie por regra de negócio."));
      } else if (m.getLineCount() > 80) {
        suggestions.add(new Suggestion(m.getId(), "metodo-longo", "med",
            "Método com " + m.getLineCount() + " linhas (" + m.getSignature()
                + "). Extraia passos nomeados."));
      }
    }
    for (DuplicationDetector.DuplicateGroup group : duplicates) {
      suggestions.add(new Suggestion(group.getLocations().get(0), "duplicacao", "med",
          group.getLocations().size() + " métodos com o mesmo corpo estrutural ("
              + group.getStatementCount() + " instruções): "
              + String.join(", ", group.getLocations()) + ". Extraia o trecho comum."));
    }
    for (DeadCodeDetector.DeadMethod dead : deadMethods) {
      suggestions.add(new Suggestion(dead.id(), "remover-codigo-morto",
          "alta".equals(dead.confidence()) ? "med" : "low",
          "Provável código morto (confiança " + dead.confidence() + "): " + dead.reason() + "."));
    }
    Map<String, Integer> rank = Map.of("high", 0, "med", 1, "low", 2);
    suggestions.sort(Comparator.comparingInt((Suggestion s) -> rank.getOrDefault(s.severity, 3))
        .thenComparing(Suggestion::getTarget));
    return suggestions;
  }
}
