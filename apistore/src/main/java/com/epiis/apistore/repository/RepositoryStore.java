package com.epiis.apistore.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RepositoryStore {
  private final JdbcTemplate db;

  public RepositoryStore(JdbcTemplate db) {
    this.db = db;
  }

  public void lock() {
    db.queryForObject("SELECT id FROM tlock WHERE id=1 FOR UPDATE", Integer.class);
  }

  public Map<String, Object> activeProduct(String productId) {
    return one("SELECT * FROM tproduct WHERE id=? AND active=1", productId);
  }

  public Map<String, Object> activeCustomer(String customerId) {
    return one("SELECT * FROM tcustomer WHERE id=? AND active=1", customerId);
  }

  public void insertProduct(
      String id,
      String name,
      String category,
      String unit,
      String barcode,
      Object price,
      Object cost) {
    change(
        "INSERT INTO tproduct(id,name,category,unit,barcode,price,cost,stock,active) VALUES(?,?,?,?,?,?,?,0,1)",
        id,
        name,
        category,
        unit,
        barcode,
        price,
        cost);
  }

  public void insertCustomer(String id, String name, String phone) {
    change(
        "INSERT INTO tcustomer(id,name,phone,active,balance) VALUES(?,?,?,1,0)", id, name, phone);
  }

  public void updateProductPrice(String productId, Object price) {
    change("UPDATE tproduct SET price=? WHERE id=?", price, productId);
  }

  public void updateProductCost(String productId, Object cost) {
    change("UPDATE tproduct SET cost=? WHERE id=?", cost, productId);
  }

  public void updateProductImage(String productId, String imagePath) {
    change("UPDATE tproduct SET image_path=? WHERE id=?", imagePath, productId);
  }

  public void increaseStock(String productId, Object quantity) {
    change("UPDATE tproduct SET stock=stock+? WHERE id=?", quantity, productId);
  }

  public void insertStockMovement(
      String id,
      String productId,
      Object quantity,
      String reason,
      String operationId,
      String actor,
      LocalDateTime createdAt) {
    change(
        "INSERT INTO tstock(id,product_id,quantity,reason,operation_id,actor,created_at) VALUES(?,?,?,?,?,?,?)",
        id,
        productId,
        quantity,
        reason,
        operationId,
        actor,
        createdAt);
  }

  public void insertCashMovement(
      String id,
      String operationId,
      Object amount,
      String method,
      String reason,
      String actor,
      LocalDateTime createdAt) {
    change(
        "INSERT INTO tcash(id,operation_id,amount,method,reason,actor,created_at) VALUES(?,?,?,?,?,?,?)",
        id,
        operationId,
        amount,
        method,
        reason,
        actor,
        createdAt);
  }

  public List<Map<String, Object>> operations(String operationId) {
    return list("SELECT type,actor FROM toperation WHERE id=?", operationId);
  }

  public void insertOperation(
      String operationId, String type, String actor, LocalDateTime createdAt) {
    change(
        "INSERT INTO toperation(id,type,actor,created_at) VALUES(?,?,?,?)",
        operationId,
        type,
        actor,
        createdAt);
  }

  public Map<String, Object> sale(String saleId) {
    return one("SELECT * FROM tsale WHERE id=?", saleId);
  }

  public Map<String, Object> purchase(String purchaseId) {
    return one("SELECT * FROM tpurchase WHERE id=?", purchaseId);
  }

  public Map<String, Object> payment(String paymentId) {
    return one("SELECT * FROM tpayment WHERE id=?", paymentId);
  }

  public void insertSale(
      String id, String customerId, String method, String actor, LocalDateTime createdAt) {
    change(
        "INSERT INTO tsale(id,customer_id,method,total,actor,created_at) VALUES(?,?,?,0,?,?)",
        id,
        customerId,
        method,
        actor,
        createdAt);
  }

  public void insertSaleDetail(
      String id,
      String saleId,
      String productId,
      Object quantity,
      Object price,
      Object cost,
      Object subtotal) {
    change(
        "INSERT INTO tsale_detail(id,sale_id,product_id,quantity,price,cost,subtotal) VALUES(?,?,?,?,?,?,?)",
        id,
        saleId,
        productId,
        quantity,
        price,
        cost,
        subtotal);
  }

  public void updateSaleTotal(String saleId, Object total) {
    change("UPDATE tsale SET total=? WHERE id=?", total, saleId);
  }

  public void increaseCustomerBalance(String customerId, Object amount) {
    change("UPDATE tcustomer SET balance=balance+? WHERE id=?", amount, customerId);
  }

  public void decreaseCustomerBalance(String customerId, Object amount) {
    change("UPDATE tcustomer SET balance=balance-? WHERE id=?", amount, customerId);
  }

  public void insertPurchase(
      String id, String supplier, String actor, LocalDateTime createdAt) {
    change(
        "INSERT INTO tpurchase(id,supplier,total,actor,created_at) VALUES(?,?,0,?,?)",
        id,
        supplier,
        actor,
        createdAt);
  }

  public void insertPurchaseDetail(
      String id,
      String purchaseId,
      String productId,
      Object quantity,
      Object cost,
      Object subtotal) {
    change(
        "INSERT INTO tpurchase_detail(id,purchase_id,product_id,quantity,cost,subtotal) VALUES(?,?,?,?,?,?)",
        id,
        purchaseId,
        productId,
        quantity,
        cost,
        subtotal);
  }

  public void updatePurchaseTotal(String purchaseId, Object total) {
    change("UPDATE tpurchase SET total=? WHERE id=?", total, purchaseId);
  }

  public void insertPayment(
      String id,
      String customerId,
      Object amount,
      String method,
      Object remaining,
      String actor,
      LocalDateTime createdAt) {
    change(
        "INSERT INTO tpayment(id,customer_id,amount,method,remaining,actor,created_at) VALUES(?,?,?,?,?,?,?)",
        id,
        customerId,
        amount,
        method,
        remaining,
        actor,
        createdAt);
  }

  public List<Map<String, Object>> salesForCustomer(String customerId) {
    return list(
        "SELECT * FROM tsale WHERE customer_id=? ORDER BY created_at DESC", customerId);
  }

  public List<Map<String, Object>> saleDetailsForCustomer(String customerId) {
    return list(
        "SELECT d.*,p.name,p.unit,p.image_path FROM tsale_detail d JOIN tsale s ON s.id=d.sale_id JOIN tproduct p ON p.id=d.product_id WHERE s.customer_id=? ORDER BY s.created_at DESC",
        customerId);
  }

  public List<Map<String, Object>> paymentsForCustomer(String customerId) {
    return list(
        "SELECT * FROM tpayment WHERE customer_id=? ORDER BY created_at DESC", customerId);
  }

  public List<Map<String, Object>> cashMovementsForOperation(String operationId) {
    return list("SELECT * FROM tcash WHERE operation_id=?", operationId);
  }

  public List<Map<String, Object>> salesHistory() {
    return list("SELECT * FROM tsale ORDER BY created_at DESC LIMIT 200");
  }

  public List<Map<String, Object>> topProducts(LocalDateTime start, LocalDateTime end) {
    return list(
        "SELECT p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path,SUM(d.quantity) quantity_sold "
            + "FROM tsale s JOIN tsale_detail d ON d.sale_id=s.id JOIN tproduct p ON p.id=d.product_id "
            + "WHERE s.created_at>=? AND s.created_at<? AND p.active=1 AND p.stock>0 "
            + "GROUP BY p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path "
            + "ORDER BY quantity_sold DESC,COUNT(DISTINCT s.id) DESC,p.name ASC LIMIT 10",
        start,
        end);
  }

  public List<Map<String, Object>> purchasesHistory() {
    return list("SELECT * FROM tpurchase ORDER BY created_at DESC LIMIT 200");
  }

  public List<Map<String, Object>> stockHistory() {
    return list(
        "SELECT s.*,p.name FROM tstock s JOIN tproduct p ON p.id=s.product_id ORDER BY created_at DESC LIMIT 200");
  }

  public List<Map<String, Object>> cashMethodsSummary(
      LocalDateTime start, LocalDateTime end) {
    return list(
        "SELECT method,SUM(CASE WHEN amount>0 THEN amount ELSE 0 END) income,SUM(CASE WHEN amount<0 THEN -amount ELSE 0 END) expense,SUM(amount) net FROM tcash WHERE created_at>=? AND created_at<? GROUP BY method",
        start,
        end);
  }

  public Map<String, Object> salesTotal(LocalDateTime start, LocalDateTime end) {
    return one(
        "SELECT COALESCE(SUM(total),0) total FROM tsale WHERE created_at>=? AND created_at<?",
        start,
        end);
  }

  public Map<String, Object> grossProfit(LocalDateTime start, LocalDateTime end) {
    return one(
        "SELECT COALESCE(SUM(d.subtotal-ROUND(d.quantity*d.cost,2)),0) gross FROM tsale_detail d JOIN tsale s ON s.id=d.sale_id WHERE s.created_at>=? AND s.created_at<?",
        start,
        end);
  }

  public List<Map<String, Object>> cashMovements(LocalDateTime start, LocalDateTime end) {
    return list(
        "SELECT * FROM tcash WHERE created_at>=? AND created_at<? ORDER BY created_at DESC",
        start,
        end);
  }

  private int change(String sql, Object... args) {
    return db.update(sql, args);
  }

  private List<Map<String, Object>> list(String sql, Object... args) {
    return db.queryForList(sql, args);
  }

  private Map<String, Object> one(String sql, Object... args) {
    var rows = list(sql, args);
    if (rows.size() != 1) throw new IllegalArgumentException("Registro no encontrado.");
    return rows.get(0);
  }
}
