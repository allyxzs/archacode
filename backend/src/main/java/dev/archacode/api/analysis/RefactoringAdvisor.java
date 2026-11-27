package dev.archacode.api.analysis;

import java.util.ArrayList;
import java.util.List;

/**
 * Gera sugestões de refatoração a partir das métricas coletadas.
 * Cada regra traduz um sinal (complexidade, tamanho, duplicação) em ação.
 */
public class RefactoringAdvisor {

  public static class Suggestion {
    private final String target;
    private final String kind;
    private final String message;

    public Suggestion(String target, String kind, String message) {
      this.target = target;
      this.kind = kind;
      this.message = message;
    }

    public String getTarget() { return target; }
    public String getKind() { return kind; }
    public String getMessage() { return message; }
  }

  public List<Suggestion> advise(List<TypeInfo> types, List<String> deadMethods) {
    List<Suggestion> suggestions = new ArrayList<>();
    for (TypeInfo t : types) {
      if (t.getComplexity() > 30) {
        suggestions.add(new Suggestion(t.getFqcn(), "extrair-classe",
            "Complexidade alta (" + t.getComplexity() + "). Considere extrair responsabilidades."));
      }
      if (t.getLineCount() > 300) {
        suggestions.add(new Suggestion(t.getFqcn(), "reduzir-classe",
            "Classe extensa (" + t.getLineCount() + " linhas). Avalie dividir em unidades menores."));
      }
    }
    for (String dead : deadMethods) {
      suggestions.add(new Suggestion(dead, "remover-codigo-morto",
          "Método sem chamadas conhecidas. Confirme e remova."));
    }
    return suggestions;
  }
}
