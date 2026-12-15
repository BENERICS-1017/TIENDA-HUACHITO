package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.HistoryResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.dto.response.TopProductResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/sale")
public class SaleController {
  private final BusinessStore business;

  public SaleController(BusinessStore business) {
    this.business = business;
  }

  @PostMapping("insert")
  public ResponseGeneric<SaleResponse> sale(@RequestBody RequestSaleInsert q, Authentication auth) {
    return ResponseGeneric.ok(business.sale(q, auth.getName()));
  }

  @GetMapping("top-products")
  public ResponseGeneric<java.util.List<TopProductResponse>> topProducts() {
    return ResponseGeneric.ok(business.topProducts());
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("getall")
  public ResponseGeneric<java.util.List<HistoryResponse>> history() {
    return ResponseGeneric.ok(business.history("sale"));
  }
}
