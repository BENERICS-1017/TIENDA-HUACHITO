package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.CreditAccountResponse;
import com.epiis.apistore.dto.response.PaymentResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/credit")
public class CreditController {
  private final BusinessStore business;

  public CreditController(BusinessStore business) {
    this.business = business;
  }

  @PostMapping("payment/insert")
  public ResponseGeneric<PaymentResponse> payment(
      @RequestBody RequestPaymentInsert q, Authentication auth) {
    return ResponseGeneric.ok(business.payment(q, auth.getName()));
  }

  @GetMapping("getbycustomer/{id}")
  public ResponseGeneric<CreditAccountResponse> credit(@PathVariable String id) {
    return ResponseGeneric.ok(business.credit(id));
  }
}
