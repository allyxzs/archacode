package dev.archacode.api.analysis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Duplicação estrutural (clone tipo-2): métodos cujos corpos têm a mesma
 * impressão digital com identificadores e literais abstraídos. Corpos
 * triviais (getters etc.) ficam fora por limiar mínimo de tamanho.
 */
@Component
public class DuplicationDetector {

  static final int MIN_STATEMENTS = 4;
  static final int MIN_TOKENS = 50;

  public static class DuplicateGroup {
    private final String fingerprint;
    private final List<String> locations;
    private final int statementCount;

    public DuplicateGroup(String fingerprint, List<String> locations, int statementCount) {
      this.fingerprint = fingerprint;
      this.locations = locations;
      this.statementCount = statementCount;
    }

    public String getFingerprint() { return fingerprint; }
    public List<String> getLocations() { return locations; }
    public int getStatementCount() { return statementCount; }
  }

  public List<DuplicateGroup> detect(List<MethodInfo> methods) {
    Map<String, List<MethodInfo>> byFingerprint = new HashMap<>();
    for (MethodInfo m : methods) {
      if (m.getName().equals("<init>") // atribuição de campos é boilerplate, não clone
          || m.getFingerprint() == null
          || m.getStatementCount() < MIN_STATEMENTS
          || m.getTokenCount() < MIN_TOKENS) {
        continue;
      }
      byFingerprint.computeIfAbsent(m.getFingerprint(), k -> new ArrayList<>()).add(m);
    }
    List<DuplicateGroup> groups = new ArrayList<>();
    for (Map.Entry<String, List<MethodInfo>> e : byFingerprint.entrySet()) {
      if (e.getValue().size() < 2) {
        continue;
      }
      List<String> locations = e.getValue().stream().map(MethodInfo::getId).sorted().toList();
      groups.add(new DuplicateGroup(e.getKey(), locations,
          e.getValue().get(0).getStatementCount()));
    }
    groups.sort(Comparator.comparingInt((DuplicateGroup g) -> g.getLocations().size())
        .reversed().thenComparing(DuplicateGroup::getFingerprint));
    return groups;
  }
}
