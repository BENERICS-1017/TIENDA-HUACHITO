package com.epiis.apistore.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;

public record PurchaseResponse(
    String id,
    String supplier,
    BigDecimal total,
    String actor,
    @JsonProperty("created_at") Object createdAt)
    implements HistoryResponse {
  public static PurchaseResponse from(Map<String, Object> row) {
    return new PurchaseResponse(
        (String) row.get("id"),
        (String) row.get("supplier"),
        (BigDecimal) row.get("total"),
        (String) row.get("actor"),
        row.get("created_at"));
  }
}
