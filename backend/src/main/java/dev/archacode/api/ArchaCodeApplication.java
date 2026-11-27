package dev.archacode.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Ponto de entrada da API do ArchaCode. */
@SpringBootApplication
public class ArchaCodeApplication {
  public static void main(String[] args) {
    SpringApplication.run(ArchaCodeApplication.class, args);
  }
}
