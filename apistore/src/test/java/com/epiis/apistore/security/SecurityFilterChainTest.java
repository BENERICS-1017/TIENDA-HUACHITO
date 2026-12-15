package com.epiis.apistore.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.business.KeycloakSellerService;
import com.epiis.apistore.controller.CashController;
import com.epiis.apistore.controller.ControllerResponseHelper;
import com.epiis.apistore.controller.GeneralController;
import com.epiis.apistore.controller.SaleController;
import com.epiis.apistore.controller.SellerController;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.dto.request.RequestSellerCreate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = GeneralController.class)
@Import({
  SecurityConfig.class,
  CashController.class,
  ControllerResponseHelper.class,
  SaleController.class,
  SellerController.class,
  SecurityFilterChainTest.WebSecurityTestConfiguration.class
})
class SecurityFilterChainTest {
  @Configuration
  @EnableWebSecurity
  static class WebSecurityTestConfiguration {}

  @Autowired private MockMvc mockMvc;

  @MockitoBean private JwtDecoder jwtDecoder;

  @MockitoBean private KeycloakSellerService keycloakSellerService;
  @MockitoBean private BusinessStore business;

  @Test
  void allowsHealthAndRejectsUnauthenticatedRequests() throws Exception {
    mockMvc.perform(get("/health")).andExpect(status().isNotFound());
    mockMvc.perform(get("/product-images/missing.jpg")).andExpect(status().isNotFound());
    mockMvc.perform(get("/api-docs")).andExpect(status().isNotFound());
    mockMvc.perform(get("/docs")).andExpect(status().isNotFound());
    mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    mockMvc.perform(get("/private")).andExpect(status().isUnauthorized());
  }

  @Test
  void appliesRealmRolesToProtectedRequests() throws Exception {
    when(jwtDecoder.decode("seller-token")).thenReturn(jwtWithRoles("SELLER"));
    when(jwtDecoder.decode("customer-token")).thenReturn(jwtWithRoles("CUSTOMER"));

    mockMvc
        .perform(get("/private").header("Authorization", "Bearer seller-token"))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/private").header("Authorization", "Bearer customer-token"))
        .andExpect(status().isForbidden());
  }

  @Test
  void deniesCashSummaryToAnonymousUsersAndSellersBeforeCallingBusiness() throws Exception {
    when(jwtDecoder.decode("seller-token")).thenReturn(jwtWithRoles("SELLER"));

    mockMvc.perform(get("/cash/summary").param("date", "2026-12-15"))
        .andExpect(status().isUnauthorized());
    mockMvc.perform(get("/cash/summary").param("date", "2026-12-15")
            .header("Authorization", "Bearer seller-token"))
        .andExpect(status().isForbidden());

    verifyNoInteractions(business);
  }

  @Test
  void returnsBusinessMessageInBadRequestWhenAnAuthenticatedSaleExceedsStock() throws Exception {
    when(jwtDecoder.decode("seller-token")).thenReturn(jwtWithRoles("SELLER"));
    when(business.sale(any(RequestSaleInsert.class), eq("user")))
        .thenThrow(new IllegalArgumentException("Stock insuficiente: Arroz"));

    mockMvc.perform(post("/sale/insert")
            .header("Authorization", "Bearer seller-token")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "operationId":"22222222-2222-4222-8222-222222222221",
                  "method":"CASH",
                  "items":[{"productId":"arroz","quantity":7}]
                }
                """))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.type").value("warning"))
        .andExpect(jsonPath("$.listMessage[0]").value("Stock insuficiente: Arroz"));
  }

  @Test
  void onlyAdminsCanCreateSellers() throws Exception {
    when(jwtDecoder.decode("admin-token")).thenReturn(jwtWithRoles("ADMIN"));
    when(jwtDecoder.decode("seller-token")).thenReturn(jwtWithRoles("SELLER"));
    String request =
        """
                {
                  "name":"Vendedor Uno",
                  "username":"vendedor1",
                  "email":"vendedor@example.com",
                  "password":"TemporaryPass123"
                }
                """;

    mockMvc
        .perform(
            post("/admin/users/seller")
                .header("Authorization", "Bearer admin-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.data.username").value("vendedor1"))
        .andExpect(jsonPath("$.data.role").value("SELLER"));
    verify(keycloakSellerService).createSeller(any(RequestSellerCreate.class), eq("token"));
    mockMvc
        .perform(
            post("/admin/users/seller")
                .header("Authorization", "Bearer seller-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
        .andExpect(status().isForbidden());
  }

  @Test
  void rejectsShortTemporaryPasswordsBeforeCallingKeycloak() throws Exception {
    when(jwtDecoder.decode("admin-token")).thenReturn(jwtWithRoles("ADMIN"));

    mockMvc
        .perform(
            post("/admin/users/seller")
                .header("Authorization", "Bearer admin-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                                {
                                  "name":"Vendedor Uno",
                                  "username":"vendedor1",
                                  "email":"vendedor@example.com",
                                  "password":"short"
                                }
                                """))
        .andExpect(status().isBadRequest());
    verifyNoInteractions(keycloakSellerService);
  }

  private static Jwt jwtWithRoles(String... roles) {
    return Jwt.withTokenValue("token")
        .header("alg", "none")
        .claim("sub", "user")
        .claim("realm_access", Map.of("roles", List.of(roles)))
        .build();
  }
}
