package com.epiis.apistore.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Página de productos que coincide con los filtros.")
public record ProductSearchPageResponse(
    List<ProductResponse> items,
    int page,
    int size,
    long totalElements,
    int totalPages) {}
