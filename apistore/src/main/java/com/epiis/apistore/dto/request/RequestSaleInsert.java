package com.epiis.apistore.dto.request;

public record RequestSaleInsert(
    String operationId, String customerId, String method, java.util.List<Line> items) {
  public record Line(String productId, java.math.BigDecimal quantity) {}
}
