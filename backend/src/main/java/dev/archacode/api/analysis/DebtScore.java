package dev.archacode.api.analysis;

/**
 * Índice de dívida técnica 0–100 (maior = pior), fórmula única e documentada:
 * complexidade média dos tipos (até 40), pico de complexidade (até 20),
 * fração de métodos mortos (até 25) e grupos duplicados por tipo (até 15).
 */
public final class DebtScore {

  private DebtScore() {}

  public static double compute(double averageComplexity, int maxComplexity,
      int deadMethods, int totalMethods, int duplicateGroups, int totalTypes) {
    if (totalTypes == 0) {
      return 0;
    }
    double avgPart = Math.min(40, averageComplexity * 4);
    double peakPart = Math.min(20, maxComplexity * 0.5);
    double deadPart = totalMethods == 0 ? 0 : 25.0 * deadMethods / totalMethods;
    double dupPart = Math.min(15, 15.0 * duplicateGroups / totalTypes);
    double total = avgPart + peakPart + deadPart + dupPart;
    return Math.round(Math.min(100, total) * 10) / 10.0;
  }
}
