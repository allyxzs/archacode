package dev.archacode.api.report;

import java.util.List;
import java.util.Map;

/** Modelo de relatório consolidado de dívida técnica. */
public class TechDebtReport {

  private final String projectId;
  private final int totalTypes;
  private final int totalMethods;
  private final int deadMethodCount;
  private final int duplicateGroupCount;
  private final double averageComplexity;
  private final int maxComplexity;
  private final List<Map<String, Object>> hotspots;
  private final double debtScore;

  public TechDebtReport(String projectId, int totalTypes, int totalMethods,
      int deadMethodCount, int duplicateGroupCount, double averageComplexity,
      int maxComplexity, List<Map<String, Object>> hotspots, double debtScore) {
    this.projectId = projectId;
    this.totalTypes = totalTypes;
    this.totalMethods = totalMethods;
    this.deadMethodCount = deadMethodCount;
    this.duplicateGroupCount = duplicateGroupCount;
    this.averageComplexity = averageComplexity;
    this.maxComplexity = maxComplexity;
    this.hotspots = hotspots;
    this.debtScore = debtScore;
  }

  public String getProjectId() { return projectId; }
  public int getTotalTypes() { return totalTypes; }
  public int getTotalMethods() { return totalMethods; }
  public int getDeadMethodCount() { return deadMethodCount; }
  public int getDuplicateGroupCount() { return duplicateGroupCount; }
  public double getAverageComplexity() { return averageComplexity; }
  public int getMaxComplexity() { return maxComplexity; }
  public List<Map<String, Object>> getHotspots() { return hotspots; }
  public double getDebtScore() { return debtScore; }
}
