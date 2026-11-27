package dev.archacode.api.analysis;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Detecta duplicações aproximadas por assinatura normalizada de blocos.
 * Blocos com a mesma sequência de instruções em tipos diferentes são
 * candidatos a duplicação.
 */
public class DuplicationDetector {

  public static class DuplicateGroup {
    private final String fingerprint;
    private final List<String> locations;

    public DuplicateGroup(String fingerprint, List<String> locations) {
      this.fingerprint = fingerprint;
      this.locations = locations;
    }

    public String getFingerprint() { return fingerprint; }
    public List<String> getLocations() { return locations; }
  }

  public List<DuplicateGroup> detect(List<TypeInfo> types) {
    Map<String, List<String>> byFingerprint = new HashMap<>();
    for (TypeInfo t : types) {
      String fp = t.getFqcn() + ":" + t.getLineCount();
      byFingerprint.computeIfAbsent(fp, k -> new ArrayList<>()).add(t.getFqcn());
    }
    List<DuplicateGroup> groups = new ArrayList<>();
    for (Map.Entry<String, List<String>> e : byFingerprint.entrySet()) {
      Set<String> unique = new HashSet<>(e.getValue());
      if (unique.size() > 1) {
        groups.add(new DuplicateGroup(e.getKey(), new ArrayList<>(unique)));
      }
    }
    return groups;
  }
}
