package com.epiis.apistore.controller;

import com.epiis.apistore.business.KeycloakSellerService;
import com.epiis.apistore.dto.request.RequestSellerCreate;
import com.epiis.apistore.generic.ResponseGeneric;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/users")
public class SellerController {
  private final KeycloakSellerService keycloakSellerService;

  public SellerController(KeycloakSellerService keycloakSellerService) {
    this.keycloakSellerService = keycloakSellerService;
  }

  @PostMapping("/seller")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<ResponseGeneric<Object>> createSeller(
      @Valid @RequestBody RequestSellerCreate request, JwtAuthenticationToken authentication) {
    keycloakSellerService.createSeller(request, authentication.getToken().getTokenValue());
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(ResponseGeneric.ok(Map.of("username", request.username(), "role", "SELLER")));
  }
}
