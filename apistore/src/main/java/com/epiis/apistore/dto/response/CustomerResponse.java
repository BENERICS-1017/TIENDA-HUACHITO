package com.epiis.apistore.dto.response;

import com.epiis.apistore.entity.EntityCustomer;
import java.math.BigDecimal;
import java.util.Map;

public record CustomerResponse(
    String id, String name, String phone, BigDecimal balance, boolean active) {
  public static CustomerResponse from(EntityCustomer customer) {
    return new CustomerResponse(
        customer.id, customer.name, customer.phone, customer.balance, customer.active);
  }

  public static CustomerResponse from(Map<String, Object> customer) {
    return new CustomerResponse(
        (String) customer.get("id"),
        (String) customer.get("name"),
        (String) customer.get("phone"),
        (BigDecimal) customer.get("balance"),
        active(customer.get("active")));
  }

  private static boolean active(Object value) {
    if (value instanceof Boolean result) return result;
    if (value instanceof Number result) return result.intValue() != 0;
    return Boolean.parseBoolean(String.valueOf(value));
  }
}
