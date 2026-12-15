package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record StockMovementResponse(
    String id,
    @JsonProperty("product_id") String productId,
    BigDecimal quantity,
    String reason,
    @JsonProperty("operation_id") String operationId,
    String actor,
    @JsonProperty("created_at") Object createdAt,
    String name)
    implements HistoryResponse {
  public static StockMovementResponse from(Map<String, Object> row) {
    return new StockMovementResponse(
        (String) row.get("id"),
        (String) row.get("product_id"),
        (BigDecimal) row.get("quantity"),
        (String) row.get("reason"),
        (String) row.get("operation_id"),
        (String) row.get("actor"),
        row.get("created_at"),
        (String) row.get("name"));
  }
}
