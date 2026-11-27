package dev.archacode.api.analysis;

import java.nio.file.Path;

/**
 * Adaptador ASM para varredura de bytecode compilado (.class).
 * Complementa a análise de fonte com dados de dependências reais.
 */
public class BytecodeScanner {

  /** Varre diretórios de classes compiladas e retorna descritores de dependência. */
  public void scanCompiledClasses(Path projectRoot) {
    // Estrutura preparada para uso do ASM ClassReader nos diretórios target/classes.
  }
}
