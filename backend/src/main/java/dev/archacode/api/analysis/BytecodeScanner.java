package dev.archacode.api.analysis;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.springframework.stereotype.Component;

/**
 * Varredura de bytecode compilado (.class) com ASM: complementa a análise de
 * fonte com dependências reais — superclasse, interfaces, tipos de campos e
 * assinaturas e donos de instruções de invocação. Só arestas entre classes
 * encontradas no próprio projeto viram dependência; referências externas são
 * contadas à parte.
 */
@Component
public class BytecodeScanner {

  static final int MAX_CLASS_FILES = 20_000;

  /** Dependência entre classes compiladas do projeto. */
  public record BytecodeDependency(String source, String target, int references) {}

  public static class BytecodeResult {
    private final int classesScanned;
    private final int classFilesFound;
    private final boolean truncated;
    private final List<BytecodeDependency> dependencies;
    private final int externalReferences;
    private final List<String> failures;

    public BytecodeResult(int classesScanned, int classFilesFound, boolean truncated,
        List<BytecodeDependency> dependencies, int externalReferences, List<String> failures) {
      this.classesScanned = classesScanned;
      this.classFilesFound = classFilesFound;
      this.truncated = truncated;
      this.dependencies = dependencies;
      this.externalReferences = externalReferences;
      this.failures = failures;
    }

    public int getClassesScanned() { return classesScanned; }
    public int getClassFilesFound() { return classFilesFound; }
    public boolean isTruncated() { return truncated; }
    public List<BytecodeDependency> getDependencies() { return dependencies; }
    public int getExternalReferences() { return externalReferences; }
    public List<String> getFailures() { return failures; }
  }

  public BytecodeResult scan(Path projectRoot) throws IOException {
    Path root = projectRoot.toAbsolutePath().normalize();
    List<Path> classFiles = new ArrayList<>();
    Files.walkFileTree(root, new SimpleFileVisitor<>() {
      @Override
      public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
        String name = dir.getFileName() == null ? "" : dir.getFileName().toString();
        if (!dir.equals(root) && (name.equals(".git") || name.equals("node_modules"))) {
          return FileVisitResult.SKIP_SUBTREE;
        }
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
        String name = file.getFileName().toString();
        if (name.endsWith(".class") && !name.equals("module-info.class")
            && !name.equals("package-info.class")) {
          classFiles.add(file);
        }
        return FileVisitResult.CONTINUE;
      }

      @Override
      public FileVisitResult visitFileFailed(Path file, IOException exc) {
        return FileVisitResult.CONTINUE;
      }
    });
    classFiles.sort(Comparator.naturalOrder());
    boolean truncated = classFiles.size() > MAX_CLASS_FILES;
    List<Path> toScan = truncated ? classFiles.subList(0, MAX_CLASS_FILES) : classFiles;

    // Primeira passada: quais classes são do projeto.
    Map<Path, ClassReader> readers = new LinkedHashMap<>();
    Set<String> projectClasses = new HashSet<>();
    List<String> failures = new ArrayList<>();
    for (Path file : toScan) {
      try (InputStream in = Files.newInputStream(file)) {
        ClassReader reader = new ClassReader(in);
        // getClassName valida o cabeçalho: .class corrompido falha aqui, não depois.
        String className = reader.getClassName().replace('/', '.');
        readers.put(file, reader);
        projectClasses.add(className);
      } catch (IOException | RuntimeException e) {
        failures.add(root.relativize(file).toString().replace('\\', '/')
            + ": " + String.valueOf(e.getMessage()));
      }
    }

    Map<String, Integer> edges = new LinkedHashMap<>();
    int[] external = {0};
    for (ClassReader reader : readers.values()) {
      String source = reader.getClassName().replace('/', '.');
      Set<String> refs = new HashSet<>();
      reader.accept(new ClassVisitor(Opcodes.ASM9) {
        @Override
        public void visit(int version, int access, String name, String signature,
            String superName, String[] interfaces) {
          addRef(refs, superName);
          if (interfaces != null) {
            for (String iface : interfaces) {
              addRef(refs, iface);
            }
          }
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor,
            String signature, Object value) {
          addTypeRefs(refs, Type.getType(descriptor));
          return null;
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor,
            String signature, String[] exceptions) {
          addTypeRefs(refs, Type.getReturnType(descriptor));
          for (Type arg : Type.getArgumentTypes(descriptor)) {
            addTypeRefs(refs, arg);
          }
          if (exceptions != null) {
            for (String ex : exceptions) {
              addRef(refs, ex);
            }
          }
          return new MethodVisitor(Opcodes.ASM9) {
            @Override
            public void visitMethodInsn(int opcode, String owner, String name2,
                String descriptor2, boolean isInterface) {
              addRef(refs, owner);
            }

            @Override
            public void visitFieldInsn(int opcode, String owner, String name2,
                String descriptor2) {
              addRef(refs, owner);
            }

            @Override
            public void visitTypeInsn(int opcode, String type) {
              addRef(refs, type);
            }
          };
        }
      }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
      for (String ref : refs) {
        if (ref.equals(source)) {
          continue;
        }
        if (projectClasses.contains(ref)) {
          edges.merge(source + "->" + ref, 1, Integer::sum);
        } else {
          external[0]++;
        }
      }
    }

    List<BytecodeDependency> dependencies = edges.entrySet().stream()
        .map(e -> {
          String[] parts = e.getKey().split("->", 2);
          return new BytecodeDependency(parts[0], parts[1], e.getValue());
        })
        .sorted(Comparator.comparing(BytecodeDependency::source)
            .thenComparing(BytecodeDependency::target))
        .toList();
    return new BytecodeResult(readers.size(), classFiles.size(), truncated,
        dependencies, external[0], failures);
  }

  private void addRef(Set<String> refs, String internalName) {
    if (internalName == null || internalName.isBlank() || internalName.startsWith("[")) {
      return;
    }
    refs.add(internalName.replace('/', '.'));
  }

  private void addTypeRefs(Set<String> refs, Type type) {
    if (type.getSort() == Type.ARRAY) {
      addTypeRefs(refs, type.getElementType());
    } else if (type.getSort() == Type.OBJECT) {
      refs.add(type.getClassName());
    }
  }
}
