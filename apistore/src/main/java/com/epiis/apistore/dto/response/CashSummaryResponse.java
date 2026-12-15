package com.epiis.apistore.dto.response;

import java.util.List;

public record CashSummaryResponse(
    List<CashMethodSummaryResponse> cash,
    SalesTotalResponse sales,
    GrossProfitResponse profit,
    List<CashMovementResponse> movements) {}
