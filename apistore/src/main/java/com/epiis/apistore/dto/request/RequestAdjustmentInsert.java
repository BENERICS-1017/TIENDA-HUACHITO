package com.epiis.apistore.dto.request;

public record RequestAdjustmentInsert(
    String operationId, String productId, java.math.BigDecimal quantity, String reason) {}
