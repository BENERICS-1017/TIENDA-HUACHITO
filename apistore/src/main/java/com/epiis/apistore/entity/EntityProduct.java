package com.epiis.apistore.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "tproduct")
public class EntityProduct {
  @Id public String id;
  public String name;
  public String category;
  public String unit;
  public String barcode;
  public BigDecimal price;
  public BigDecimal cost;
  public BigDecimal stock;
  public boolean active;
  public String imagePath;
}
