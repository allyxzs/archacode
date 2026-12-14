package dev.archacode.api.report;

import java.util.List;
import java.util.Map;

/** Relatório consolidado de dívida técnica de um projeto escavado. */
public class TechDebtReport {

  private final String projectId;
  private final String projectName;
  private final String rootPath;
  private final int totalTypes;
  private final int totalMethods;
  private final int deadMethodCount;
  private final int duplicateGroupCount;
  private final double averageComplexity;
  private final int maxComplexity;
  private final List<Map<String, Object>> hotspots;
  private final List<String> deadMethods;
  private final double debtScore;
  private final int filesScanned;
  private final int filesParsed;
  private final int parseFailureCount;
  private final String analyzedAt;

  public TechDebtReport(String projectId, String projectName, String rootPath,
      int totalTypes, int totalMethods, int deadMethodCount, int duplicateGroupCount,
      double averageComplexity, int maxComplexity, List<Map<String, Object>> hotspots,
      List<String> deadMethods, double debtScore, int filesScanned, int filesParsed,
      int parseFailureCount, String analyzedAt) {
    this.projectId = projectId;
    this.projectName = projectName;
    this.rootPath = rootPath;
    this.totalTypes = totalTypes;
    this.totalMethods = totalMethods;
    this.deadMethodCount = deadMethodCount;
    this.duplicateGroupCount = duplicateGroupCount;
    this.averageComplexity = averageComplexity;
    this.maxComplexity = maxComplexity;
    this.hotspots = hotspots;
    this.deadMethods = deadMethods;
    this.debtScore = debtScore;
    this.filesScanned = filesScanned;
    this.filesParsed = filesParsed;
    this.parseFailureCount = parseFailureCount;
    this.analyzedAt = analyzedAt;
  }

  public String getProjectId() { return projectId; }
  public String getProjectName() { return projectName; }
  public String getRootPath() { return rootPath; }
  public int getTotalTypes() { return totalTypes; }
  public int getTotalMethods() { return totalMethods; }
  public int getDeadMethodCount() { return deadMethodCount; }
  public int getDuplicateGroupCount() { return duplicateGroupCount; }
  public double getAverageComplexity() { return averageComplexity; }
  public int getMaxComplexity() { return maxComplexity; }
  public List<Map<String, Object>> getHotspots() { return hotspots; }
  public List<String> getDeadMethods() { return deadMethods; }
  public double getDebtScore() { return debtScore; }
  public int getFilesScanned() { return filesScanned; }
  public int getFilesParsed() { return filesParsed; }
  public int getParseFailureCount() { return parseFailureCount; }
  public String getAnalyzedAt() { return analyzedAt; }
}
