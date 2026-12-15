package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record PaymentResponse(
    String id,
    @JsonProperty("customer_id") String customerId,
    BigDecimal amount,
    String method,
    BigDecimal remaining,
    String actor,
    @JsonProperty("created_at") Object createdAt) {
  public static PaymentResponse from(Map<String, Object> row) {
    return new PaymentResponse(
        (String) row.get("id"),
        (String) row.get("customer_id"),
        (BigDecimal) row.get("amount"),
        (String) row.get("method"),
        (BigDecimal) row.get("remaining"),
        (String) row.get("actor"),
        row.get("created_at"));
  }
}
