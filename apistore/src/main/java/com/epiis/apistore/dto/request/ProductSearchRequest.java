package com.epiis.apistore.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

@Schema(description = "Filtros opcionales para buscar productos activos.")
public class ProductSearchRequest {
  @Size(max = 100, message = "La búsqueda no puede superar 100 caracteres.")
  @Schema(description = "Busca por nombre o código de barras.", example = "arroz")
  private String text;

  @Size(max = 80, message = "La categoría no puede superar 80 caracteres.")
  @Schema(description = "Filtra por categoría, sin distinguir mayúsculas.", example = "Abarrotes")
  private String category;

  @DecimalMin(value = "0.00", message = "El precio mínimo no puede ser negativo.")
  @Schema(description = "Precio mínimo inclusivo.", example = "1.00")
  private BigDecimal minPrice;

  @DecimalMin(value = "0.00", message = "El precio máximo no puede ser negativo.")
  @Schema(description = "Precio máximo inclusivo.", example = "20.00")
  private BigDecimal maxPrice;

  @Schema(description = "True para productos con stock; false para productos agotados.")
  private Boolean inStock;

  @Min(value = 0, message = "La página debe ser cero o mayor.")
  @Max(value = 100000, message = "La página solicitada es demasiado grande.")
  @Schema(defaultValue = "0", minimum = "0", maximum = "100000")
  private int page = 0;

  @Min(value = 1, message = "El tamaño de página debe ser al menos 1.")
  @Max(value = 100, message = "El tamaño de página no puede superar 100.")
  @Schema(defaultValue = "20", minimum = "1", maximum = "100")
  private int size = 20;

  public String getText() {
    return text;
  }

  public void setText(String text) {
    this.text = text;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public BigDecimal getMinPrice() {
    return minPrice;
  }

  public void setMinPrice(BigDecimal minPrice) {
    this.minPrice = minPrice;
  }

  public BigDecimal getMaxPrice() {
    return maxPrice;
  }

  public void setMaxPrice(BigDecimal maxPrice) {
    this.maxPrice = maxPrice;
  }

  public Boolean getInStock() {
    return inStock;
  }

  public void setInStock(Boolean inStock) {
    this.inStock = inStock;
  }

  public int getPage() {
    return page;
  }

  public void setPage(int page) {
    this.page = page;
  }

  public int getSize() {
    return size;
  }

  public void setSize(int size) {
    this.size = size;
  }
}
