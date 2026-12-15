package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record SaleResponse(
    String id,
    @JsonProperty("customer_id") String customerId,
    String method,
    BigDecimal total,
    String actor,
    @JsonProperty("created_at") Object createdAt)
    implements HistoryResponse {
  public static SaleResponse from(Map<String, Object> row) {
    return new SaleResponse(
        (String) row.get("id"),
        (String) row.get("customer_id"),
        (String) row.get("method"),
        (BigDecimal) row.get("total"),
        (String) row.get("actor"),
        row.get("created_at"));
  }
}
