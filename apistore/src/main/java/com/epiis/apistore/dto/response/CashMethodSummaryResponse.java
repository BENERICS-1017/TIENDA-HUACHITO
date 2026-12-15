package com.epiis.apistore.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record CashMethodSummaryResponse(
    String method, BigDecimal income, BigDecimal expense, BigDecimal net) {
  public static CashMethodSummaryResponse from(Map<String, Object> row) {
    return new CashMethodSummaryResponse(
        (String) row.get("method"),
        (BigDecimal) row.get("income"),
        (BigDecimal) row.get("expense"),
        (BigDecimal) row.get("net"));
  }
}
