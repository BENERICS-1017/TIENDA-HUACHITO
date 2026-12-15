package com.epiis.apistore.security;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

  @Bean
  @SuppressWarnings("java:S4502")
  SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    var converter = jwtAuthenticationConverter();

    return http
        // CSRF does not apply because API authentication uses bearer tokens, not cookies or
        // sessions.
        .csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            authorize ->
                authorize
            .requestMatchers(
                    "/health",
                    "/product-images/**",
                    "/api-docs",
                    "/api-docs/**",
                    "/docs",
                    "/docs/**",
                    "/swagger-ui/**")
                    .permitAll()
                    .anyRequest()
                    .hasAnyRole("ADMIN", "SELLER"))
        .oauth2ResourceServer(
            resourceServer -> resourceServer.jwt(jwt -> jwt.jwtAuthenticationConverter(converter)))
        .build();
  }

  JwtAuthenticationConverter jwtAuthenticationConverter() {
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(
        jwt -> {
          var authorities = new ArrayList<GrantedAuthority>();
          if (jwt.getClaim("realm_access") instanceof Map<?, ?> realmAccess
              && realmAccess.get("roles") instanceof Collection<?> roles) {
            for (var role : roles) {
              if ("ADMIN".equals(role) || "SELLER".equals(role)) {
                authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
              }
            }
          }
          return authorities;
        });
    return converter;
  }
}
