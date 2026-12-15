package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record CashMovementResponse(
    String id,
    @JsonProperty("operation_id") String operationId,
    BigDecimal amount,
    String method,
    String reason,
    String actor,
    @JsonProperty("created_at") Object createdAt) {
  public static CashMovementResponse from(Map<String, Object> row) {
    return new CashMovementResponse(
        (String) row.get("id"),
        (String) row.get("operation_id"),
        (BigDecimal) row.get("amount"),
        (String) row.get("method"),
        (String) row.get("reason"),
        (String) row.get("actor"),
        row.get("created_at"));
  }
}
