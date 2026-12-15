package com.epiis.apistore.controller;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.dto.request.*;
import com.epiis.apistore.dto.response.CustomerResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/customer")
public class CustomerController {
  private final BusinessStore business;

  public CustomerController(BusinessStore business) {
    this.business = business;
  }

  @GetMapping("getall")
  public ResponseGeneric<List<CustomerResponse>> customers() {
    return ResponseGeneric.ok(business.customers());
  }

  @PostMapping("insert")
  public ResponseGeneric<CustomerResponse> insertCustomer(@RequestBody RequestCustomerInsert q) {
    return ResponseGeneric.ok(business.insertCustomer(q));
  }
}
