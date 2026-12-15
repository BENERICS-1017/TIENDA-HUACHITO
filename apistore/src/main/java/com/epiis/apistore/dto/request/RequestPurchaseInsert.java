package com.epiis.apistore.dto.request;

public record RequestPurchaseInsert(
    String operationId, String supplier, java.util.List<Line> items) {
  public record Line(String productId, java.math.BigDecimal quantity, java.math.BigDecimal cost) {}
}
