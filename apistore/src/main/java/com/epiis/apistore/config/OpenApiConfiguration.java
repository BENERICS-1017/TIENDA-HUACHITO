package com.epiis.apistore.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfiguration {
  @Bean
  OpenAPI storeOpenApi() {
    return new OpenAPI()
        .info(
            new Info()
                .title("Huachito - API de gestión de tienda")
                .version("1.0.0")
                .description(
                    "API para ventas, productos, inventario y caja. Los endpoints protegidos "
                        + "requieren un token Bearer emitido por Keycloak."))
        .components(
            new Components()
                .addSecuritySchemes(
                    "bearerAuth",
                    new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")));
  }
}
