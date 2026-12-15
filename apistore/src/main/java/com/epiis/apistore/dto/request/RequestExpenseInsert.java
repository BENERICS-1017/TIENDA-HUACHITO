package com.epiis.apistore.dto.request;

public record RequestExpenseInsert(
    String operationId, java.math.BigDecimal amount, String method, String reason) {}
