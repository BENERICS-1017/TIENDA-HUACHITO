package com.epiis.apistore.dto.response;

import java.math.BigDecimal;
import java.util.Map;

public record SalesTotalResponse(BigDecimal total) {
  public static SalesTotalResponse from(Map<String, Object> row) {
    return new SalesTotalResponse((BigDecimal) row.get("total"));
  }
}
