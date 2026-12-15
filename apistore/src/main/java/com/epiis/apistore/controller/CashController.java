package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.CashMovementResponse;
import com.epiis.apistore.dto.response.CashSummaryResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cash")
public class CashController {
  private final BusinessStore business;

  public CashController(BusinessStore business) {
    this.business = business;
  }

  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping("expense")
  public ResponseGeneric<List<CashMovementResponse>> expense(
      @RequestBody RequestExpenseInsert q, Authentication auth) {
    return ResponseGeneric.ok(business.expense(q, auth.getName()));
  }

  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping("summary")
  public ResponseGeneric<CashSummaryResponse> summary(@RequestParam String date) {
    return ResponseGeneric.ok(business.summary(date));
  }
}
