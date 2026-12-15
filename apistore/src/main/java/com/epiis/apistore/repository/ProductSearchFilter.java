package com.epiis.apistore.repository;

import java.math.BigDecimal;

public record ProductSearchFilter(
    String text, String category, BigDecimal minPrice, BigDecimal maxPrice, Boolean inStock) {}
