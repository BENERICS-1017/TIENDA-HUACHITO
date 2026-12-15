package com.epiis.apistore.dto.response;

import java.util.List;

public record CreditAccountResponse(
    CustomerResponse customer,
    List<SaleResponse> sales,
    List<SaleDetailResponse> details,
    List<PaymentResponse> payments) {}
