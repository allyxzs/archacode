package dev.archacode.api.analysis;

import dev.archacode.api.analysis.JavaSourceAnalyzer.AnalysisResult;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Orquestra a escavação completa: fonte (JavaParser), bytecode (ASM), código
 * morto, duplicações, sugestões e índice de dívida. Usado pela API e pela CLI.
 */
@Component
public class AnalysisEngine {

  private final JavaSourceAnalyzer analyzer;
  private final BytecodeScanner bytecodeScanner;
  private final DeadCodeDetector deadCodeDetector;
  private final DuplicationDetector duplicationDetector;
  private final RefactoringAdvisor refactoringAdvisor;

  public AnalysisEngine(JavaSourceAnalyzer analyzer, BytecodeScanner bytecodeScanner,
      DeadCodeDetector deadCodeDetector, DuplicationDetector duplicationDetector,
      RefactoringAdvisor refactoringAdvisor) {
    this.analyzer = analyzer;
    this.bytecodeScanner = bytecodeScanner;
    this.deadCodeDetector = deadCodeDetector;
    this.duplicationDetector = duplicationDetector;
    this.refactoringAdvisor = refactoringAdvisor;
  }

  /** Resultado completo de uma escavação. */
  public static class EngineResult {
    private final AnalysisResult source;
    private final BytecodeScanner.BytecodeResult bytecode;
    private final List<DeadCodeDetector.DeadMethod> deadMethods;
    private final List<DuplicationDetector.DuplicateGroup> duplicates;
    private final List<RefactoringAdvisor.Suggestion> suggestions;
    private final double averageComplexity;
    private final int maxComplexity;
    private final double debtScore;
    private final List<TypeInfo> hotspots;

    public EngineResult(AnalysisResult source, BytecodeScanner.BytecodeResult bytecode,
        List<DeadCodeDetector.DeadMethod> deadMethods,
        List<DuplicationDetector.DuplicateGroup> duplicates,
        List<RefactoringAdvisor.Suggestion> suggestions,
        double averageComplexity, int maxComplexity, double debtScore,
        List<TypeInfo> hotspots) {
      this.source = source;
      this.bytecode = bytecode;
      this.deadMethods = deadMethods;
      this.duplicates = duplicates;
      this.suggestions = suggestions;
      this.averageComplexity = averageComplexity;
      this.maxComplexity = maxComplexity;
      this.debtScore = debtScore;
      this.hotspots = hotspots;
    }

    public AnalysisResult getSource() { return source; }
    public BytecodeScanner.BytecodeResult getBytecode() { return bytecode; }
    public List<DeadCodeDetector.DeadMethod> getDeadMethods() { return deadMethods; }
    public List<DuplicationDetector.DuplicateGroup> getDuplicates() { return duplicates; }
    public List<RefactoringAdvisor.Suggestion> getSuggestions() { return suggestions; }
    public double getAverageComplexity() { return averageComplexity; }
    public int getMaxComplexity() { return maxComplexity; }
    public double getDebtScore() { return debtScore; }
    public List<TypeInfo> getHotspots() { return hotspots; }
  }

  public EngineResult analyze(Path root) throws IOException {
    AnalysisResult source = analyzer.analyze(root);
    BytecodeScanner.BytecodeResult bytecode = bytecodeScanner.scan(root);
    List<DeadCodeDetector.DeadMethod> dead =
        deadCodeDetector.detect(source.getMethods(), source.getCalls());
    List<DuplicationDetector.DuplicateGroup> duplicates =
        duplicationDetector.detect(source.getMethods());
    List<RefactoringAdvisor.Suggestion> suggestions = refactoringAdvisor.advise(
        source.getTypes(), source.getMethods(), dead, duplicates,
        source.getTypeDependencies());

    int typeCount = source.getTypes().size();
    double avg = typeCount == 0 ? 0 : source.getTypes().stream()
        .mapToInt(TypeInfo::getComplexity).average().orElse(0);
    int max = source.getTypes().stream().mapToInt(TypeInfo::getComplexity).max().orElse(0);
    double debt = DebtScore.compute(avg, max, dead.size(), source.getMethods().size(),
        duplicates.size(), typeCount);
    List<TypeInfo> hotspots = source.getTypes().stream()
        .sorted(Comparator.comparingInt(TypeInfo::getComplexity).reversed()
            .thenComparing(Comparator.comparingInt(TypeInfo::getLineCount).reversed()))
        .limit(10)
        .toList();
    return new EngineResult(source, bytecode, dead, duplicates, suggestions,
        Math.round(avg * 10) / 10.0, max, debt, hotspots);
  }
}
