package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.business.ProductImageStorage;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.ProductSearchPageResponse;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springdoc.core.annotations.ParameterObject;

@RestController
@RequestMapping("/product")
@SecurityRequirement(name = "bearerAuth")
public class ProductController {
  private final BusinessStore business;
  private final ProductImageStorage images;

  public ProductController(BusinessStore business, ProductImageStorage images) {
    this.business = business;
    this.images = images;
  }

  @GetMapping("getall")
  public ResponseGeneric<List<ProductResponse>> products(Authentication auth) {
    return ResponseGeneric.ok(
        business.products(
            auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))));
  }

  @Operation(
      summary = "Buscar productos con filtros dinámicos",
      description =
          "Combina búsqueda por nombre o código, categoría, rango de precios y disponibilidad. "
              + "Solo incluye productos activos. La paginación empieza en cero.")
  @ApiResponses({
    @ApiResponse(responseCode = "200", description = "Página de productos encontrada."),
    @ApiResponse(responseCode = "400", description = "Filtros o paginación inválidos."),
    @ApiResponse(responseCode = "401", description = "Se requiere un token de acceso."),
    @ApiResponse(responseCode = "403", description = "El usuario no tiene un rol permitido.")
  })
  @GetMapping("search")
  public ResponseGeneric<ProductSearchPageResponse> searchProducts(
      @Valid @ParameterObject @ModelAttribute ProductSearchRequest request,
      Authentication auth) {
    boolean admin =
        auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    return ResponseGeneric.ok(business.searchProducts(request, admin));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("insert")
  public ResponseGeneric<ProductResponse> insertProduct(
      @RequestBody RequestProductInsert q, Authentication auth) {
    return ResponseGeneric.ok(business.insertProduct(q, auth.getName()));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("update")
  public ResponseGeneric<ProductResponse> updateProduct(
      @RequestBody RequestProductUpdate q, Authentication auth) {
    return ResponseGeneric.ok(business.updateProduct(q, auth.getName()));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping(value = "{productId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseGeneric<ProductResponse> uploadProductImage(
      @PathVariable String productId, @RequestParam("image") MultipartFile image) {
    business.requireProduct(productId);
    String imagePath = images.save(productId, image);
    return ResponseGeneric.ok(business.updateProductImage(productId, imagePath));
  }
}
