package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestSellerCreate;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class KeycloakSellerService {
  private static final ParameterizedTypeReference<Map<String, Object>> ROLE_TYPE =
      new ParameterizedTypeReference<>() {};

  private final RestClient restClient;
  private final String adminUrl;
  private final String realm;

  public KeycloakSellerService(
      RestClient.Builder builder,
      @Value("${keycloak.admin-url:http://localhost:8088/auth}") String adminUrl,
      @Value("${keycloak.realm:store-realm}") String realm) {
    this.restClient = builder.build();
    this.adminUrl = adminUrl;
    this.realm = realm;
  }

  public void createSeller(RequestSellerCreate request, String accessToken) {
    Map<String, Object> sellerRole = getSellerRole(accessToken);
    URI location = createUser(request, accessToken);
    String userId = userId(location);
    assignSellerRole(userId, sellerRole, accessToken);
  }

  private Map<String, Object> getSellerRole(String accessToken) {
    try {
      Map<String, Object> role =
          restClient
              .get()
              .uri(endpoint("admin", "realms", realm, "roles", "SELLER"))
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
              .retrieve()
              .body(ROLE_TYPE);
      if (role == null || role.get("id") == null) {
        throw new KeycloakProvisioningException("Keycloak no devolvió el rol de vendedor.", null);
      }
      return role;
    } catch (KeycloakProvisioningException e) {
      throw e;
    } catch (RestClientException e) {
      throw new KeycloakProvisioningException(
          "No se pudo verificar el rol de vendedor en Keycloak.", e);
    }
  }

  private URI createUser(RequestSellerCreate request, String accessToken) {
    var representation =
        Map.of(
            "username", request.username(),
            "enabled", true,
            "email", request.email(),
            "firstName", request.name(),
            "requiredActions", List.of("UPDATE_PASSWORD"),
            "credentials",
                List.of(
                    Map.of("type", "password", "value", request.password(), "temporary", true)));
    try {
      var response =
          restClient
              .post()
              .uri(endpoint("admin", "realms", realm, "users"))
              .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
              .contentType(MediaType.APPLICATION_JSON)
              .body(representation)
              .retrieve()
              .toBodilessEntity();
      URI location = response.getHeaders().getLocation();
      if (location == null) {
        throw new KeycloakProvisioningException(
            "Keycloak creó el usuario, pero no devolvió su identificador.", null);
      }
      return location;
    } catch (HttpClientErrorException.Conflict e) {
      throw new DataIntegrityViolationException("El nombre de usuario ya existe.", e);
    } catch (KeycloakProvisioningException | DataIntegrityViolationException e) {
      throw e;
    } catch (RestClientException e) {
      throw new KeycloakProvisioningException("No se pudo crear el usuario en Keycloak.", e);
    }
  }

  private void assignSellerRole(String userId, Map<String, Object> sellerRole, String accessToken) {
    try {
      restClient
          .post()
          .uri(endpoint("admin", "realms", realm, "users", userId, "role-mappings", "realm"))
          .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
          .contentType(MediaType.APPLICATION_JSON)
          .body(List.of(sellerRole))
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientException e) {
      throw new KeycloakProvisioningException(
          "La cuenta se creó, pero no se pudo asignar el rol de vendedor.", e);
    }
  }

  private URI endpoint(String... path) {
    return UriComponentsBuilder.fromUriString(adminUrl).pathSegment(path).build().toUri();
  }

  private String userId(URI location) {
    List<String> segments = UriComponentsBuilder.fromUri(location).build().getPathSegments();
    if (segments.isEmpty()) {
      throw new KeycloakProvisioningException(
          "Keycloak creó el usuario, pero devolvió una ubicación inválida.", null);
    }
    return segments.getLast();
  }
}
