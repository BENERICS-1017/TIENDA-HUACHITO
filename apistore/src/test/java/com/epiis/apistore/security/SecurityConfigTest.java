package com.epiis.apistore.security;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

class SecurityConfigTest {
  private final JwtAuthenticationConverter converter =
      new SecurityConfig().jwtAuthenticationConverter();

  @Test
  void mapsOnlySupportedRealmRolesToAuthorities() {
    var jwt =
        Jwt.withTokenValue("token")
            .header("alg", "none")
            .claim("realm_access", Map.of("roles", List.of("ADMIN", "SELLER", "CUSTOMER")))
            .build();

    assertEquals(Set.of("ROLE_ADMIN", "ROLE_SELLER"), roleAuthorities(jwt));
  }

  @Test
  void ignoresMissingOrMalformedRealmRoleClaims() {
    var missingRealm =
        Jwt.withTokenValue("token").header("alg", "none").claim("sub", "user").build();
    var invalidRealm =
        Jwt.withTokenValue("token")
            .header("alg", "none")
            .claim("sub", "user")
            .claim("realm_access", "invalid")
            .build();
    var invalidRoles =
        Jwt.withTokenValue("token")
            .header("alg", "none")
            .claim("sub", "user")
            .claim("realm_access", Map.of("roles", "ADMIN"))
            .build();

    assertEquals(Set.of(), roleAuthorities(missingRealm));
    assertEquals(Set.of(), roleAuthorities(invalidRealm));
    assertEquals(Set.of(), roleAuthorities(invalidRoles));
  }

  private Set<String> roleAuthorities(Jwt jwt) {
    return converter.convert(jwt).getAuthorities().stream()
        .map(Object::toString)
        .filter(authority -> authority.startsWith("ROLE_"))
        .collect(Collectors.toSet());
  }
}
