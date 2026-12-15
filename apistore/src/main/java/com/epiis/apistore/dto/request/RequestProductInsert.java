package com.epiis.apistore.dto.request;

public record RequestProductInsert(
    String name,
    String category,
    String unit,
    String barcode,
    java.math.BigDecimal price,
    java.math.BigDecimal cost,
    java.math.BigDecimal stock) {}
