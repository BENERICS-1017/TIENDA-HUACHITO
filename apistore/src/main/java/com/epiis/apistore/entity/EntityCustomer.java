package com.epiis.apistore.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "tcustomer")
public class EntityCustomer {
  @Id public String id;
  public String name;
  public String phone;
  public boolean active;
  public BigDecimal balance;
}
