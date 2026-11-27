package dev.archacode.api.web;

import java.io.IOException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Tratamento global de erros da API. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(IOException.class)
  public ResponseEntity<Map<String, String>> handleIo(IOException e) {
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(Map.of("error", "Falha ao ler o projeto: " + e.getMessage()));
  }
}
