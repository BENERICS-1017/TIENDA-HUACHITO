package com.epiis.apistore.business;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.epiis.apistore.dto.request.RequestSellerCreate;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class KeycloakSellerServiceTest {
  private static final String BASE_URL = "http://keycloak:8080/auth";
  private static final String REALM_URL = BASE_URL + "/admin/realms/store-realm";
  private static final String TOKEN = "admin-access-token";
  private static final RequestSellerCreate REQUEST =
      new RequestSellerCreate(
          "Vendedor Uno", "vendedor1", "vendedor@example.com", "TemporaryPass123");

  @Test
  void createsEnabledUserWithTemporaryPasswordAndSellerRole() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    var service = new KeycloakSellerService(builder, BASE_URL, "store-realm");

    server
        .expect(requestTo(REALM_URL + "/roles/SELLER"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header("Authorization", "Bearer " + TOKEN))
        .andRespond(
            withSuccess(
                "{\"id\":\"seller-role-id\",\"name\":\"SELLER\",\"clientRole\":false}",
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo(REALM_URL + "/users"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("Authorization", "Bearer " + TOKEN))
        .andExpect(
            content()
                .json(
                    """
                        {
                          "username":"vendedor1",
                          "enabled":true,
                          "email":"vendedor@example.com",
                          "firstName":"Vendedor Uno",
                          "requiredActions":["UPDATE_PASSWORD"],
                          "credentials":[
                            {"type":"password","value":"TemporaryPass123","temporary":true}
                          ]
                        }
                        """))
        .andRespond(withStatus(CREATED).header("Location", REALM_URL + "/users/user-id"));
    server
        .expect(requestTo(REALM_URL + "/users/user-id/role-mappings/realm"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("Authorization", "Bearer " + TOKEN))
        .andExpect(
            content()
                .json("[{\"id\":\"seller-role-id\",\"name\":\"SELLER\",\"clientRole\":false}]"))
        .andRespond(withSuccess());

    service.createSeller(REQUEST, TOKEN);

    server.verify();
  }

  @Test
  void reportsDuplicateUsernamesAsConflicts() {
    RestClient.Builder builder = RestClient.builder();
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    var service = new KeycloakSellerService(builder, BASE_URL, "store-realm");

    server
        .expect(requestTo(REALM_URL + "/roles/SELLER"))
        .andRespond(
            withSuccess(
                "{\"id\":\"seller-role-id\",\"name\":\"SELLER\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(REALM_URL + "/users")).andRespond(withStatus(CONFLICT));

    assertThrows(DataIntegrityViolationException.class, () -> service.createSeller(REQUEST, TOKEN));
    server.verify();
  }
}
