package com.epiis.apistore.controller;

import org.springframework.web.bind.annotation.*;

@RestController
public class GeneralController {
  @GetMapping("/health")
  public java.util.Map<String, String> health() {
    return java.util.Map.of("status", "UP");
  }
}
