package dev.archacode.api.web;

import java.io.IOException;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Erros da API sempre em JSON, sem vazar stack trace. */
@RestControllerAdvice
public class GlobalExceptionHandler {

  @ExceptionHandler(IOException.class)
  public ResponseEntity<Map<String, String>> handleIo(IOException e) {
    return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
        .body(Map.of("error", "Falha ao ler o projeto: " + e.getMessage()));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<Map<String, String>> handleMalformedJson(
      HttpMessageNotReadableException e) {
    return ResponseEntity.badRequest()
        .body(Map.of("error", "Corpo da requisição não é um JSON válido"));
  }

  @ExceptionHandler(DataAccessException.class)
  public ResponseEntity<Map<String, String>> handleGraphUnavailable(DataAccessException e) {
    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
        .body(Map.of("error",
            "Grafo Neo4j indisponível. Suba o banco (docker compose up -d) e tente de novo."));
  }
}
