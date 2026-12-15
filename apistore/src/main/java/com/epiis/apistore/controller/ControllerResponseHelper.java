package com.epiis.apistore.controller;

import com.epiis.apistore.business.KeycloakProvisioningException;
import com.epiis.apistore.generic.ResponseGeneric;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ControllerResponseHelper {
  @ExceptionHandler({IllegalArgumentException.class, java.time.DateTimeException.class})
  public ResponseEntity<?> invalid(RuntimeException e) {
    return ResponseEntity.badRequest().body(ResponseGeneric.warning(e.getMessage()));
  }

  @ExceptionHandler(BindException.class)
  public ResponseEntity<?> invalidParameters(BindException e) {
    String message =
        e.getFieldErrors().stream()
            .map(error -> error.getDefaultMessage())
            .filter(java.util.Objects::nonNull)
            .findFirst()
            .orElse("Los parámetros enviados no son válidos.");
    return ResponseEntity.badRequest().body(ResponseGeneric.warning(message));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  public ResponseEntity<?> conflict() {
    return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(
            ResponseGeneric.warning("Registro duplicado o datos fuera de los límites permitidos."));
  }

  @ExceptionHandler(KeycloakProvisioningException.class)
  public ResponseEntity<?> keycloakFailure(KeycloakProvisioningException e) {
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(ResponseGeneric.warning(e.getMessage()));
  }
}
