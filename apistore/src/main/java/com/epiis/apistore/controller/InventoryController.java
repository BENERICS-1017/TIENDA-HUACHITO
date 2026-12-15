package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.HistoryResponse;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inventory")
public class InventoryController {
  private final BusinessStore business;

  public InventoryController(BusinessStore business) {
    this.business = business;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("adjust")
  public ResponseGeneric<ProductResponse> adjust(
      @RequestBody RequestAdjustmentInsert q, Authentication auth) {
    return ResponseGeneric.ok(business.adjust(q, auth.getName()));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("getall")
  public ResponseGeneric<java.util.List<HistoryResponse>> history() {
    return ResponseGeneric.ok(business.history("stock"));
  }
}
