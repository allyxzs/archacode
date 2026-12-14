package dev.archacode.api.analysis;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.RecordDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.ThisExpr;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Analisador estático baseado em JavaParser.
 *
 * <p>Extrai tipos (incluindo aninhados e anotações), métodos e construtores com
 * complexidade ciclomática (1 + pontos de decisão), resolve chamadas entre
 * métodos do próprio projeto por nome/aridade com desambiguação por escopo
 * (this, tipo estático, variável/campo tipado) e mapeia dependências entre
 * tipos. Sem resolução de símbolos completa: chamada ambígua não vira aresta
 * inventada — é contada em {@code ambiguousCalls}.
 */
@Component
public class JavaSourceAnalyzer {

  static final int MAX_FILES = 20_000;
  static final long MAX_FILE_BYTES = 2L * 1024 * 1024;
  private static final Set<String> SKIP_DIRS = Set.of(
      "target", "build", "out", "bin", "obj", "dist", "node_modules",
      ".git", ".idea", ".gradle", ".next", ".settings", "__pycache__");
  private static final Set<String> ENTRY_ANNOTATIONS = Set.of(
      "Test", "ParameterizedTest", "RepeatedTest", "TestFactory", "TestTemplate",
      "BeforeEach", "AfterEach", "BeforeAll", "AfterAll",
      "Override", "GetMapping", "PostMapping", "PutMapping", "DeleteMapping",
      "PatchMapping", "RequestMapping", "EventListener", "Scheduled", "Bean",
      "PostConstruct", "PreDestroy", "ExceptionHandler", "MessageMapping",
      "SubscribeMapping", "OnMessage", "KafkaListener", "RabbitListener",
      "JmsListener", "SqsListener", "StreamListener");

  /** Arquivo que não pôde ser analisado (erro de parse ou tamanho). */
  public record ParseFailure(String file, String message) {}

  /** Resultado consolidado da varredura do projeto. */
  public static class AnalysisResult {
    private final List<TypeInfo> types;
    private final List<MethodInfo> methods;
    private final List<CallEdge> calls;
    private final List<TypeDependency> typeDependencies;
    private final int filesScanned;
    private final int filesParsed;
    private final List<ParseFailure> parseFailures;
    private final boolean truncated;
    private final int ambiguousCalls;
    private final int unresolvedCalls;

    public AnalysisResult(List<TypeInfo> types, List<MethodInfo> methods, List<CallEdge> calls,
        List<TypeDependency> typeDependencies, int filesScanned, int filesParsed,
        List<ParseFailure> parseFailures, boolean truncated, int ambiguousCalls,
        int unresolvedCalls) {
      this.types = types;
      this.methods = methods;
      this.calls = calls;
      this.typeDependencies = typeDependencies;
      this.filesScanned = filesScanned;
      this.filesParsed = filesParsed;
      this.parseFailures = parseFailures;
      this.truncated = truncated;
      this.ambiguousCalls = ambiguousCalls;
      this.unresolvedCalls = unresolvedCalls;
    }

    public List<TypeInfo> getTypes() { return types; }
    public List<MethodInfo> getMethods() { return methods; }
    public List<CallEdge> getCalls() { return calls; }
    public List<TypeDependency> getTypeDependencies() { return typeDependencies; }
    public int getFilesScanned() { return filesScanned; }
    public int getFilesParsed() { return filesParsed; }
    public List<ParseFailure> getParseFailures() { return parseFailures; }
    public boolean isTruncated() { return truncated; }
    public int getAmbiguousCalls() { return ambiguousCalls; }
    public int getUnresolvedCalls() { return unresolvedCalls; }
  }

  /** Unidade compilada com o caminho relativo ao projeto. */
  private record Unit(Path file, String relativePath, CompilationUnit cu) {}

  /** Tipo bruto antes da atribuição final de id (colisões de FQCN). */
  private static class RawType {
    TypeDeclaration<?> decl;
    Unit unit;
    String fqcn;
    String kind;
    String packageName;
    String id;
    final List<RawMethod> methods = new ArrayList<>();
    final Map<String, String> fieldTypes = new HashMap<>();
  }

  private static class RawMethod {
    CallableDeclaration<?> decl;
    RawType owner;
    String id;
    String name;
    String signature;
    int arity;
    int complexity;
    int lineCount;
    String visibility;
    boolean entryPoint;
    String entryReason;
    String fingerprint;
    int statementCount;
    int tokenCount;
  }

  public AnalysisResult analyze(Path projectRoot) throws IOException {
    Path root = projectRoot.toAbsolutePath().normalize();
    List<Path> files = collectJavaFiles(root);
    boolean truncated = files.size() > MAX_FILES;
    if (truncated) {
      files = files.subList(0, MAX_FILES);
    }

    ParserConfiguration config = new ParserConfiguration()
        .setLanguageLevel(ParserConfiguration.LanguageLevel.BLEEDING_EDGE);
    JavaParser parser = new JavaParser(config);

    List<Unit> units = new ArrayList<>();
    List<ParseFailure> failures = new ArrayList<>();
    for (Path file : files) {
      String rel = root.relativize(file).toString().replace('\\', '/');
      try {
        if (Files.size(file) > MAX_FILE_BYTES) {
          failures.add(new ParseFailure(rel, "arquivo maior que 2 MiB, ignorado"));
          continue;
        }
        ParseResult<CompilationUnit> parsed = parser.parse(file);
        if (!parsed.isSuccessful() || parsed.getResult().isEmpty()) {
          String msg = parsed.getProblems().isEmpty()
              ? "erro de parse"
              : firstLine(parsed.getProblems().get(0).getMessage());
          failures.add(new ParseFailure(rel, msg));
          continue;
        }
        units.add(new Unit(file, rel, parsed.getResult().get()));
      } catch (IOException | RuntimeException e) {
        failures.add(new ParseFailure(rel, firstLine(String.valueOf(e.getMessage()))));
      }
    }

    List<RawType> rawTypes = new ArrayList<>();
    for (Unit unit : units) {
      collectTypes(unit, rawTypes);
    }
    assignTypeIds(rawTypes);
    for (RawType type : rawTypes) {
      collectMethods(type);
    }

    Resolver resolver = new Resolver(rawTypes);
    Map<String, CallEdge> callMap = new LinkedHashMap<>();
    Map<String, TypeDependency> depMap = new LinkedHashMap<>();
    int[] callStats = new int[2]; // ambíguas, não resolvidas
    for (RawType type : rawTypes) {
      final RawType current = type;
      collectTypeDependencies(current, resolver, depMap);
      for (RawMethod method : type.methods) {
        collectCalls(method, resolver, callMap, depMap, callStats);
      }
    }

    List<TypeInfo> types = new ArrayList<>();
    List<MethodInfo> methods = new ArrayList<>();
    for (RawType type : rawTypes) {
      int typeComplexity = type.methods.stream().mapToInt(m -> m.complexity).sum();
      int lineCount = type.decl.getRange()
          .map(r -> r.end.line - r.begin.line + 1).orElse(0);
      types.add(new TypeInfo(type.id, type.fqcn, type.decl.getNameAsString(), type.kind,
          type.packageName, typeComplexity, lineCount, type.unit.relativePath(),
          type.methods.size()));
      for (RawMethod m : type.methods) {
        methods.add(new MethodInfo(m.id, type.id, type.fqcn, m.name, m.signature, m.complexity,
            m.lineCount, m.visibility, m.entryPoint, m.entryReason, m.fingerprint,
            m.statementCount, m.tokenCount));
      }
    }
    types.sort(Comparator.comparing(TypeInfo::getFqcn).thenComparing(TypeInfo::getSourcePath));
    methods.sort(Comparator.comparing(MethodInfo::getId));
    List<CallEdge> calls = new ArrayList<>(callMap.values());
    calls.sort(Comparator.comparing(CallEdge::getSource).thenComparing(CallEdge::getTarget));
    List<TypeDependency> deps = new ArrayList<>(depMap.values());
    deps.sort(Comparator.comparing(TypeDependency::getSource)
        .thenComparing(TypeDependency::getTarget).thenComparing(TypeDependency::getKind));

    return new AnalysisResult(types, methods, calls, deps, files.size(), units.size(),
        failures, truncated, callStats[0], callStats[1]);
  }

  private List<Path> collectJavaFiles(Path root) throws IOException {
    List<Path> files = new ArrayList<>();
    Files.walkFileTree(root, new SimpleFileVisitor<>() {
      @Override
      public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
        String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
        if (!dir.equals(root) && (SKIP_DIRS.contains(name)
            || (name.startsWith(".") && !name.equals(".")))) {
          return FileVisitResult.SKIP_SUBTREE;
        }
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
        if (file.getFileName().toString().endsWith(".java")) {
          files.add(file);
        }
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult visitFileFailed(Path file, IOException exc) {
        return FileVisitResult.CONTINUE;
      }
    });
    files.sort(Comparator.naturalOrder());
    return files;
  }

  private void collectTypes(Unit unit, List<RawType> out) {
    CompilationUnit cu = unit.cu();
    String packageName = cu.getPackageDeclaration()
        .map(pd -> pd.getNameAsString()).orElse("");
    for (TypeDeclaration<?> decl : cu.findAll(TypeDeclaration.class)) {
      RawType type = new RawType();
      type.decl = decl;
      type.unit = unit;
      type.packageName = packageName;
      type.kind = kindOf(decl);
      List<String> chain = new ArrayList<>();
      Node node = decl;
      while (node != null) {
        if (node instanceof TypeDeclaration<?> td) {
          chain.add(0, td.getNameAsString());
        }
        node = node.getParentNode().orElse(null);
      }
      String nested = String.join(".", chain);
      type.fqcn = packageName.isEmpty() ? nested : packageName + "." + nested;
      for (FieldDeclaration field : decl.getFields()) {
        String fieldType = simpleTypeName(field.getElementType().asString());
        for (VariableDeclarator var : field.getVariables()) {
          type.fieldTypes.put(var.getNameAsString(), fieldType);
        }
      }
      out.add(type);
    }
  }

  private String kindOf(TypeDeclaration<?> decl) {
    if (decl instanceof ClassOrInterfaceDeclaration c) {
      return c.isInterface() ? "interface" : "class";
    }
    if (decl instanceof EnumDeclaration) {
      return "enum";
    }
    if (decl instanceof RecordDeclaration) {
      return "record";
    }
    if (decl instanceof AnnotationDeclaration) {
      return "annotation";
    }
    return "class";
  }

  /** FQCN único vira o id; colisão (mesma classe em main/test) ganha sufixo de origem. */
  private void assignTypeIds(List<RawType> types) {
    Map<String, Integer> counts = new HashMap<>();
    for (RawType t : types) {
      counts.merge(t.fqcn, 1, Integer::sum);
    }
    for (RawType t : types) {
      if (counts.get(t.fqcn) == 1) {
        t.id = t.fqcn;
      } else {
        int line = t.decl.getBegin().map(p -> p.line).orElse(0);
        t.id = t.fqcn + "@" + t.unit.relativePath() + ":" + line;
      }
    }
  }

  private void collectMethods(RawType type) {
    for (MethodDeclaration m : type.decl.getMethods()) {
      type.methods.add(rawMethod(type, m, m.getNameAsString()));
    }
    for (ConstructorDeclaration c : type.decl.getConstructors()) {
      RawMethod m = rawMethod(type, c, "<init>");
      m.signature = type.decl.getNameAsString() + "(" + paramTypes(c) + ")";
      m.entryPoint = true;
      m.entryReason = "construtor";
      type.methods.add(m);
    }
  }

  private RawMethod rawMethod(RawType type, CallableDeclaration<?> decl, String name) {
    RawMethod m = new RawMethod();
    m.decl = decl;
    m.owner = type;
    m.name = name;
    m.arity = decl.getParameters().size();
    m.signature = name + "(" + paramTypes(decl) + ")";
    m.id = type.id + "#" + m.signature;
    m.lineCount = decl.getRange().map(r -> r.end.line - r.begin.line + 1).orElse(0);
    m.visibility = visibilityOf(decl, type);
    Node body = bodyOf(decl);
    m.complexity = body == null ? 1 : 1 + countDecisions(body);
    if (body != null) {
      List<String> tokens = fingerprintTokens(body);
      m.tokenCount = tokens.size();
      m.statementCount = countStatements(body);
      m.fingerprint = sha256(String.join(" ", tokens));
    }
    markEntryPoint(m, decl, type);
    return m;
  }

  private String paramTypes(CallableDeclaration<?> decl) {
    List<String> parts = new ArrayList<>();
    for (Parameter p : decl.getParameters()) {
      String t = p.getType().asString().replaceAll("\\s+", "");
      if (p.isVarArgs() && !t.endsWith("...")) {
        t = t.replace("[]", "") + "...";
      }
      parts.add(t);
    }
    return String.join(",", parts);
  }

  private Node bodyOf(CallableDeclaration<?> decl) {
    if (decl instanceof MethodDeclaration m) {
      return m.getBody().orElse(null);
    }
    if (decl instanceof ConstructorDeclaration c) {
      return c.getBody();
    }
    return null;
  }

  private String visibilityOf(CallableDeclaration<?> decl, RawType type) {
    if (decl.isPublic() || "interface".equals(type.kind) || "annotation".equals(type.kind)) {
      return "public";
    }
    if (decl.isPrivate()) {
      return "private";
    }
    if (decl.isProtected()) {
      return "protected";
    }
    return "package";
  }

  private void markEntryPoint(RawMethod m, CallableDeclaration<?> decl, RawType type) {
    if (decl instanceof MethodDeclaration md) {
      if (md.getNameAsString().equals("main") && md.isPublic() && md.isStatic()
          && md.getParameters().size() == 1) {
        m.entryPoint = true;
        m.entryReason = "main";
        return;
      }
      for (AnnotationExpr ann : md.getAnnotations()) {
        String annName = ann.getNameAsString();
        String simple = annName.substring(annName.lastIndexOf('.') + 1);
        if (ENTRY_ANNOTATIONS.contains(simple)) {
          m.entryPoint = true;
          m.entryReason = "@" + simple;
          return;
        }
      }
      if (md.isAbstract() || "interface".equals(type.kind) || "annotation".equals(type.kind)) {
        m.entryPoint = true;
        m.entryReason = "contrato (" + type.kind + ")";
      }
    }
  }

  /** Conta pontos de decisão sem descer em tipos aninhados/locais/anônimos. */
  private int countDecisions(Node node) {
    int[] count = {0};
    walkPruned(node, n -> {
      if (n instanceof IfStmt || n instanceof ForStmt || n instanceof ForEachStmt
          || n instanceof WhileStmt || n instanceof DoStmt || n instanceof CatchClause
          || n instanceof ConditionalExpr) {
        count[0]++;
      } else if (n instanceof SwitchStmt sw) {
        count[0] += (int) sw.getEntries().stream()
            .filter(e -> !e.getLabels().isEmpty()).count();
      } else if (n instanceof com.github.javaparser.ast.expr.SwitchExpr sw) {
        count[0] += (int) sw.getEntries().stream()
            .filter(e -> !e.getLabels().isEmpty()).count();
      } else if (n instanceof BinaryExpr b
          && (b.getOperator() == BinaryExpr.Operator.AND
              || b.getOperator() == BinaryExpr.Operator.OR)) {
        count[0]++;
      }
    });
    return count[0];
  }

  private int countStatements(Node body) {
    int[] count = {0};
    walkPruned(body, n -> {
      if (n instanceof Statement) {
        count[0]++;
      }
    });
    return count[0];
  }

  /**
   * Impressão digital estrutural do corpo: sequência de nós com identificadores
   * e literais abstraídos (clone tipo-2). Nome de método chamado é mantido.
   */
  private List<String> fingerprintTokens(Node body) {
    List<String> tokens = new ArrayList<>();
    walkPruned(body, n -> {
      String token = n.getClass().getSimpleName();
      if (n instanceof MethodCallExpr call) {
        token += ":" + call.getNameAsString() + "/" + call.getArguments().size();
      } else if (n instanceof BinaryExpr b) {
        token += ":" + b.getOperator().asString();
      } else if (n instanceof ObjectCreationExpr creation) {
        token += ":" + simpleTypeName(creation.getType().asString());
      }
      tokens.add(token);
    });
    return tokens;
  }

  /** Percorre a árvore sem entrar em tipos declarados dentro do corpo. */
  private void walkPruned(Node node, java.util.function.Consumer<Node> visitor) {
    visitor.accept(node);
    for (Node child : node.getChildNodes()) {
      if (child instanceof TypeDeclaration<?>
          || child instanceof ObjectCreationExpr creation
              && creation.getAnonymousClassBody().isPresent()) {
        if (child instanceof ObjectCreationExpr) {
          visitor.accept(child);
        }
        continue;
      }
      walkPruned(child, visitor);
    }
  }

  private void collectTypeDependencies(RawType type, Resolver resolver,
      Map<String, TypeDependency> depMap) {
    CompilationUnit cu = type.unit.cu();
    for (ImportDeclaration imp : cu.getImports()) {
      if (imp.isStatic() || imp.isAsterisk()) {
        continue;
      }
      RawType target = resolver.byFqcn(imp.getNameAsString());
      if (target != null) {
        addDep(depMap, type, target, "import");
      }
    }
    if (type.decl instanceof ClassOrInterfaceDeclaration c) {
      c.getExtendedTypes().forEach(t -> resolveDep(type, t, "heranca", resolver, depMap));
      c.getImplementedTypes().forEach(t -> resolveDep(type, t, "heranca", resolver, depMap));
    }
    if (type.decl instanceof EnumDeclaration e) {
      e.getImplementedTypes().forEach(t -> resolveDep(type, t, "heranca", resolver, depMap));
    }
    if (type.decl instanceof RecordDeclaration r) {
      r.getImplementedTypes().forEach(t -> resolveDep(type, t, "heranca", resolver, depMap));
      r.getParameters().forEach(p -> resolveNamedDep(
          type, simpleTypeName(p.getType().asString()), "campo", resolver, depMap));
    }
    for (FieldDeclaration field : type.decl.getFields()) {
      resolveNamedDep(type, simpleTypeName(field.getElementType().asString()),
          "campo", resolver, depMap);
    }
    for (RawMethod m : type.methods) {
      if (m.decl instanceof MethodDeclaration md) {
        resolveNamedDep(type, simpleTypeName(md.getType().asString()),
            "retorno", resolver, depMap);
      }
      for (Parameter p : m.decl.getParameters()) {
        resolveNamedDep(type, simpleTypeName(p.getType().asString()),
            "parametro", resolver, depMap);
      }
    }
  }

  private void resolveDep(RawType from, ClassOrInterfaceType type, String kind,
      Resolver resolver, Map<String, TypeDependency> depMap) {
    resolveNamedDep(from, simpleTypeName(type.asString()), kind, resolver, depMap);
  }

  private void resolveNamedDep(RawType from, String simpleName, String kind,
      Resolver resolver, Map<String, TypeDependency> depMap) {
    if (simpleName == null || simpleName.isBlank()) {
      return;
    }
    RawType target = resolver.resolveSimple(simpleName, from);
    if (target != null) {
      addDep(depMap, from, target, kind);
    }
  }

  private void addDep(Map<String, TypeDependency> depMap, RawType from, RawType to, String kind) {
    if (from.id.equals(to.id)) {
      return;
    }
    String key = from.id + "->" + to.id + ":" + kind;
    depMap.computeIfAbsent(key, k -> new TypeDependency(from.id, to.id, kind)).increment();
  }

  private void collectCalls(RawMethod method, Resolver resolver,
      Map<String, CallEdge> callMap, Map<String, TypeDependency> depMap, int[] stats) {
    Node body = bodyOf(method.decl);
    if (body == null) {
      return;
    }
    Map<String, String> localTypes = new HashMap<>(method.owner.fieldTypes);
    for (Parameter p : method.decl.getParameters()) {
      localTypes.put(p.getNameAsString(), simpleTypeName(p.getType().asString()));
    }
    walkPruned(body, n -> {
      if (n instanceof VariableDeclarator var) {
        localTypes.put(var.getNameAsString(), simpleTypeName(var.getType().asString()));
      }
    });
    walkPruned(body, n -> {
      if (n instanceof ObjectCreationExpr creation) {
        resolveNamedDep(method.owner, simpleTypeName(creation.getType().asString()),
            "criacao", resolver, depMap);
      } else if (n instanceof MethodCallExpr call) {
        resolveCall(method, call, localTypes, resolver, callMap, depMap, stats);
      }
    });
  }

  private void resolveCall(RawMethod caller, MethodCallExpr call,
      Map<String, String> localTypes, Resolver resolver,
      Map<String, CallEdge> callMap, Map<String, TypeDependency> depMap, int[] stats) {
    List<RawMethod> candidates = resolver.byNameArity(
        call.getNameAsString(), call.getArguments().size());
    if (candidates.isEmpty()) {
      stats[1]++;
      return;
    }
    List<RawMethod> narrowed = narrowByScope(caller, call, localTypes, candidates, resolver);
    RawMethod target = null;
    if (narrowed.size() == 1) {
      target = narrowed.get(0);
    } else if (narrowed.isEmpty() && candidates.size() == 1) {
      target = candidates.get(0);
    }
    if (target == null) {
      stats[0]++;
      return;
    }
    final RawMethod resolved = target;
    String key = caller.id + "->" + resolved.id;
    callMap.computeIfAbsent(key, k -> new CallEdge(caller.id, resolved.id)).increment();
    addDep(depMap, caller.owner, target.owner, "chamada");
  }

  private List<RawMethod> narrowByScope(RawMethod caller, MethodCallExpr call,
      Map<String, String> localTypes, List<RawMethod> candidates, Resolver resolver) {
    if (call.getScope().isEmpty() || call.getScope().get() instanceof ThisExpr) {
      return candidates.stream().filter(c -> c.owner.id.equals(caller.owner.id)).toList();
    }
    Node scope = call.getScope().get();
    String scopeType = null;
    if (scope instanceof NameExpr name) {
      String varName = name.getNameAsString();
      scopeType = localTypes.get(varName);
      if (scopeType == null && resolver.hasSimpleName(varName)) {
        scopeType = varName; // chamada estática Tipo.metodo()
      }
    }
    if (scopeType == null) {
      return List.of();
    }
    RawType owner = resolver.resolveSimple(scopeType, caller.owner);
    if (owner == null) {
      return List.of();
    }
    return candidates.stream().filter(c -> c.owner.id.equals(owner.id)).toList();
  }

  /** Índices de resolução por FQCN, nome simples e nome/aridade de método. */
  private static class Resolver {
    private final Map<String, RawType> byFqcn = new HashMap<>();
    private final Map<String, List<RawType>> bySimple = new HashMap<>();
    private final Map<String, List<RawMethod>> byNameArity = new HashMap<>();

    Resolver(List<RawType> types) {
      for (RawType t : types) {
        byFqcn.putIfAbsent(t.fqcn, t);
        bySimple.computeIfAbsent(t.decl.getNameAsString(), k -> new ArrayList<>()).add(t);
        for (RawMethod m : t.methods) {
          if (!m.name.equals("<init>")) {
            byNameArity.computeIfAbsent(m.name + "/" + m.arity, k -> new ArrayList<>()).add(m);
          }
        }
      }
    }

    RawType byFqcn(String fqcn) {
      return byFqcn.get(fqcn);
    }

    boolean hasSimpleName(String name) {
      return bySimple.containsKey(name);
    }

    List<RawMethod> byNameArity(String name, int arity) {
      return byNameArity.getOrDefault(name + "/" + arity, List.of());
    }

    /** Resolve nome simples via import explícito, mesmo pacote ou unicidade. */
    RawType resolveSimple(String simpleName, RawType from) {
      List<RawType> options = bySimple.getOrDefault(simpleName, List.of());
      if (options.isEmpty()) {
        return null;
      }
      for (ImportDeclaration imp : from.unit.cu().getImports()) {
        if (!imp.isAsterisk() && imp.getNameAsString().endsWith("." + simpleName)) {
          RawType t = byFqcn.get(imp.getNameAsString());
          if (t != null) {
            return t;
          }
        }
      }
      for (RawType t : options) {
        if (t.packageName.equals(from.packageName)) {
          return t;
        }
      }
      return options.size() == 1 ? options.get(0) : null;
    }
  }

  static String simpleTypeName(String type) {
    if (type == null) {
      return "";
    }
    String t = type.replaceAll("<.*>", "").replace("[]", "").replace("...", "").trim();
    int dot = t.lastIndexOf('.');
    if (dot >= 0) {
      t = t.substring(dot + 1);
    }
    return t.trim();
  }

  private String sha256(String text) {
    try {
      byte[] digest = MessageDigest.getInstance("SHA-256")
          .digest(text.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(digest).substring(0, 16);
    } catch (NoSuchAlgorithmException e) {
      return Integer.toHexString(text.hashCode());
    }
  }

  private String firstLine(String message) {
    if (message == null) {
      return "erro desconhecido";
    }
    String line = message.lines().findFirst().orElse(message).trim();
    return line.length() > 240 ? line.substring(0, 240) + "…" : line;
  }
}
