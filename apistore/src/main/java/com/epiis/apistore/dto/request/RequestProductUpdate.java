package com.epiis.apistore.dto.request;

public record RequestProductUpdate(
    String operationId,
    String productId,
    java.math.BigDecimal price,
    java.math.BigDecimal stock,
    String reason) {}
