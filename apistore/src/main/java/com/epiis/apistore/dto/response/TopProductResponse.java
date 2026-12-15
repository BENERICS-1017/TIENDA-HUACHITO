package com.epiis.apistore.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record TopProductResponse(
    String id,
    String name,
    String category,
    String unit,
    BigDecimal price,
    BigDecimal stock,
    BigDecimal quantitySold,
    String imageUrl) {
  public static TopProductResponse from(Map<String, Object> product) {
    String imagePath = (String) product.get("image_path");
    return new TopProductResponse(
        (String) product.get("id"),
        (String) product.get("name"),
        (String) product.get("category"),
        (String) product.get("unit"),
        (BigDecimal) product.get("price"),
        (BigDecimal) product.get("stock"),
        (BigDecimal) product.get("quantity_sold"),
        imagePath == null ? null : "/api/product-images/" + imagePath);
  }
}
