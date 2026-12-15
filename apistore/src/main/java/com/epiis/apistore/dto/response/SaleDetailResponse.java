package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record SaleDetailResponse(
    String id,
    @JsonProperty("sale_id") String saleId,
    @JsonProperty("product_id") String productId,
    BigDecimal quantity,
    BigDecimal price,
    BigDecimal cost,
    BigDecimal subtotal,
    String name,
    String unit,
    String imageUrl) {
  public static SaleDetailResponse from(Map<String, Object> row) {
    String imagePath = (String) row.get("image_path");
    return new SaleDetailResponse(
        (String) row.get("id"),
        (String) row.get("sale_id"),
        (String) row.get("product_id"),
        (BigDecimal) row.get("quantity"),
        (BigDecimal) row.get("price"),
        (BigDecimal) row.get("cost"),
        (BigDecimal) row.get("subtotal"),
        (String) row.get("name"),
        (String) row.get("unit"),
        imagePath == null ? null : "/api/product-images/" + imagePath);
  }
}
