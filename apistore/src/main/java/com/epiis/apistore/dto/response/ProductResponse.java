package com.epiis.apistore.dto.response;

import com.epiis.apistore.entity.EntityProduct;
import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.util.Map;

public record ProductResponse(
    String id,
    String name,
    String category,
    String unit,
    String barcode,
    BigDecimal price,
    @JsonInclude(JsonInclude.Include.NON_NULL) BigDecimal cost,
    BigDecimal stock,
    boolean active,
    String imageUrl) {
  public static ProductResponse from(EntityProduct product, boolean includeCost) {
    return new ProductResponse(
        product.id,
        product.name,
        product.category,
        product.unit,
        product.barcode,
        product.price,
        includeCost ? product.cost : null,
        product.stock,
        product.active,
        imageUrl(product.imagePath));
  }

  public static ProductResponse from(Map<String, Object> product) {
    return new ProductResponse(
        (String) product.get("id"),
        (String) product.get("name"),
        (String) product.get("category"),
        (String) product.get("unit"),
        (String) product.get("barcode"),
        (BigDecimal) product.get("price"),
        (BigDecimal) product.get("cost"),
        (BigDecimal) product.get("stock"),
        active(product.get("active")),
        imageUrl((String) product.get("image_path")));
  }

  private static String imageUrl(String imagePath) {
    return imagePath == null ? null : "/api/product-images/" + imagePath;
  }

  private static boolean active(Object value) {
    if (value instanceof Boolean result) return result;
    if (value instanceof Number result) return result.intValue() != 0;
    return Boolean.parseBoolean(String.valueOf(value));
  }
}
