package com.epiis.apistore.dto.request;

public record RequestPaymentInsert(
    String operationId, String customerId, java.math.BigDecimal amount, String method) {}
