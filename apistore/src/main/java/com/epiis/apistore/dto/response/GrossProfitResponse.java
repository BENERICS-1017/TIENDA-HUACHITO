package com.epiis.apistore.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record GrossProfitResponse(BigDecimal gross) {
  public static GrossProfitResponse from(Map<String, Object> row) {
    return new GrossProfitResponse((BigDecimal) row.get("gross"));
  }
}
