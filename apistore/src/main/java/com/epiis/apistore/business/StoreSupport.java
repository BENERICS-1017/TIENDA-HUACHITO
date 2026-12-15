package com.epiis.apistore.business;

import com.epiis.apistore.helper.AppTime;
import com.epiis.apistore.repository.RepositoryCustomer;
import com.epiis.apistore.repository.RepositoryProduct;
import com.epiis.apistore.repository.RepositoryStore;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class StoreSupport {
  private final RepositoryStore repository;
  private final RepositoryProduct products;
  private final RepositoryCustomer customers;

  public StoreSupport(
      RepositoryStore repository, RepositoryProduct products, RepositoryCustomer customers) {
    this.repository = repository;
    this.products = products;
    this.customers = customers;
  }

  public RepositoryStore repository() {
    return repository;
  }

  public RepositoryProduct products() {
    return products;
  }

  public RepositoryCustomer customers() {
    return customers;
  }

  public static String id() {
    return UUID.randomUUID().toString();
  }

  public static String text(String value, int max) {
    if (value == null || value.isBlank() || value.length() > max)
      throw new IllegalArgumentException("Texto requerido o demasiado largo.");
    return value.trim();
  }

  public static BigDecimal decimal(BigDecimal value, int scale, boolean zero) {
    if (value == null
        || value.signum() < 0
        || (!zero && value.signum() == 0)
        || value.stripTrailingZeros().scale() > scale
        || value.compareTo(new BigDecimal("99999999")) > 0)
      throw new IllegalArgumentException("Cantidad o importe inválido.");
    return value.setScale(scale);
  }

  public static BigDecimal money(BigDecimal value, boolean zero) {
    return decimal(value, 2, zero);
  }

  public static BigDecimal amount(Map<String, Object> row, String key) {
    return (BigDecimal) row.get(key);
  }

  public static String method(String method, boolean credit) {
    if (!Set.of("CASH", "TRANSFER").contains(method == null ? "" : method)
        && !(credit && "CREDIT".equals(method)))
      throw new IllegalArgumentException("Forma de pago inválida.");
    return method;
  }

  public static BigDecimal total(BigDecimal quantity, BigDecimal price) {
    return quantity.multiply(price).setScale(2, RoundingMode.HALF_UP);
  }

  public Map<String, Object> product(String productId) {
    return repository.activeProduct(productId);
  }

  public Map<String, Object> customer(String customerId) {
    return repository.activeCustomer(customerId);
  }

  public BigDecimal quantity(Map<String, Object> product, BigDecimal quantity) {
    return decimal(quantity, "KG".equals(product.get("unit")) ? 3 : 0, false);
  }

  public void movement(
      String productId, BigDecimal quantity, String reason, String operationId, String actor) {
    repository.increaseStock(productId, quantity);
    repository.insertStockMovement(
        id(),
        productId,
        quantity,
        reason,
        operationId,
        actor,
        AppTime.now());
  }

  public void cash(
      String operationId, BigDecimal amount, String method, String reason, String actor) {
    repository.insertCashMovement(
        id(),
        operationId,
        amount,
        method,
        reason,
        actor,
        AppTime.now());
  }

  // Serializa las escrituras de la tienda; el identificador hace seguros los reintentos.
  public boolean begin(String operationId, String type, String actor) {
    repository.lock();
    try {
      UUID.fromString(operationId);
    } catch (Exception e) {
      throw new IllegalArgumentException("Identificador de operación inválido.");
    }
    List<Map<String, Object>> existing = repository.operations(operationId);
    if (!existing.isEmpty()) {
      var row = existing.getFirst();
      if (!type.equals(row.get("type")) || !actor.equals(row.get("actor")))
        throw new IllegalArgumentException("Identificador ya utilizado.");
      return false;
    }
    repository.insertOperation(operationId, type, actor, AppTime.now());
    return true;
  }
}
