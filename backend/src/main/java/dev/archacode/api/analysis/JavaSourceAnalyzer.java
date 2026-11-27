package dev.archacode.api.analysis;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Analisador estático baseado em JavaParser.
 * Extrai tipos, métodos e complexidade ciclomática aproximada por contagem
 * de pontos de decisão na AST.
 */
public class JavaSourceAnalyzer {

  /** Resultado consolidado da varredura do projeto. */
  public static class AnalysisResult {
    private final List<TypeInfo> types;
    private final List<MethodInfo> methods;

    public AnalysisResult(List<TypeInfo> types, List<MethodInfo> methods) {
      this.types = types;
      this.methods = methods;
    }

    public List<TypeInfo> getTypes() { return types; }
    public List<MethodInfo> getMethods() { return methods; }
  }

  public AnalysisResult analyze(Path projectRoot) throws IOException {
    List<TypeInfo> types = new ArrayList<>();
    List<MethodInfo> methods = new ArrayList<>();
    try (Stream<Path> files = Files.walk(projectRoot)) {
      files.filter(p -> p.toString().endsWith(".java"))
          .forEach(p -> parseFile(projectRoot, p, types, methods));
    }
    return new AnalysisResult(types, methods);
  }

  private void parseFile(Path root, Path file,
      List<TypeInfo> types, List<MethodInfo> methods) {
    try {
      CompilationUnit cu = StaticJavaParser.parse(file);
      String packageName = cu.getPackageDeclaration()
          .map(pd -> pd.getNameAsString()).orElse("");
      for (ClassOrInterfaceDeclaration cls : cu.findAll(ClassOrInterfaceDeclaration.class)) {
        registerType(cls, packageName, types, methods);
      }
      for (EnumDeclaration en : cu.findAll(EnumDeclaration.class)) {
        registerType(en, packageName, types, methods);
      }
      for (RecordDeclaration rec : cu.findAll(RecordDeclaration.class)) {
        registerType(rec, packageName, types, methods);
      }
    } catch (IOException | RuntimeException e) {
      // Arquivos não compiláveis são ignorados pela análise estática.
    }
  }

  private void registerType(ClassOrInterfaceDeclaration cls, String packageName,
      List<TypeInfo> types, List<MethodInfo> methods) {
    registerCommon(cls, packageName, cls.isInterface() ? "interface" : "class",
        types, methods);
  }

  private void registerType(EnumDeclaration en, String packageName,
      List<TypeInfo> types, List<MethodInfo> methods) {
    registerCommon(en, packageName, "enum", types, methods);
  }

  private void registerType(RecordDeclaration rec, String packageName,
      List<TypeInfo> types, List<MethodInfo> methods) {
    registerCommon(rec, packageName, "record", types, methods);
  }

  private void registerCommon(com.github.javaparser.ast.body.TypeDeclaration<?> type,
      String packageName, String kind,
      List<TypeInfo> types, List<MethodInfo> methods) {
    String fqcn = packageName.isEmpty()
        ? type.getNameAsString()
        : packageName + "." + type.getNameAsString();
    String typeId = fqcn;
    int complexity = 1;
    int lineCount = type.getRange().map(r -> r.end.line - r.begin.line + 1).orElse(0);
    for (MethodDeclaration m : type.getMethods()) {
      int mc = countDecisions(m);
      complexity += mc;
      String sig = m.getNameAsString() + "(" + m.getParameters().size() + " args)";
      String methodId = typeId + "#" + m.getNameAsString() + "#" + m.getParameters().size();
      methods.add(new MethodInfo(methodId, fqcn, sig, mc));
    }
    types.add(new TypeInfo(typeId, fqcn, type.getNameAsString(), kind,
        packageName, complexity, lineCount));
  }

  /** Complexidade ciclomática aproximada: 1 + nº de pontos de decisão. */
  private int countDecisions(MethodDeclaration method) {
    final int[] decisions = {0};
    new VoidVisitorAdapter<Void>() {
      @Override public void visit(IfStmt n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(ForStmt n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(WhileStmt n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(DoStmt n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(SwitchStmt n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(CatchClause n, Void arg) { decisions[0]++; super.visit(n, arg); }
      @Override public void visit(ConditionalExpr n, Void arg) { decisions[0]++; super.visit(n, arg); }
    }.visit(method, null);
    return decisions[0];
  }
}
