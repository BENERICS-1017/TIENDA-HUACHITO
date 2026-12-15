package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestPurchaseInsert;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.dto.response.PurchaseResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.dto.response.TopProductResponse;
import com.epiis.apistore.helper.AppTime;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SalesService {
  private final StoreSupport store;

  public SalesService(StoreSupport store) {
    this.store = store;
  }

  public List<TopProductResponse> topProducts() {
    var end = AppTime.now();
    return store.repository().topProducts(end.minusDays(30), end).stream()
        .map(TopProductResponse::from)
        .toList();
  }

  @Transactional
  public SaleResponse sell(RequestSaleInsert request, String actor) {
    String operationId = request.operationId();
    var repository = store.repository();
    if (!store.begin(operationId, "SALE", actor))
      return SaleResponse.from(repository.sale(operationId));

    String method = StoreSupport.method(request.method(), true);
    String customerId = request.customerId();
    if ("CREDIT".equals(method)) store.customer(customerId);
    else customerId = null;
    if (request.items() == null || request.items().isEmpty() || request.items().size() > 200)
      throw new IllegalArgumentException("Agregue productos.");

    repository.insertSale(
        operationId,
        customerId,
        method,
        actor,
        AppTime.now());
    BigDecimal sum = BigDecimal.ZERO;
    for (var line : request.items()) {
      var product = store.product(line.productId());
      var quantity = store.quantity(product, line.quantity());
      if (StoreSupport.amount(product, "stock").compareTo(quantity) < 0)
        throw new IllegalArgumentException("Stock insuficiente: " + product.get("name"));
      var price = StoreSupport.amount(product, "price");
      var cost = StoreSupport.amount(product, "cost");
      var subtotal = StoreSupport.total(quantity, price);
      sum = sum.add(subtotal);
      repository.insertSaleDetail(
          StoreSupport.id(),
          operationId,
          line.productId(),
          quantity,
          price,
          cost,
          subtotal);
      store.movement(line.productId(), quantity.negate(), "SALE", operationId, actor);
    }
    if (sum.signum() == 0) throw new IllegalArgumentException("Total debe ser positivo.");
    repository.updateSaleTotal(operationId, sum);
    if ("CREDIT".equals(method))
      repository.increaseCustomerBalance(customerId, sum);
    else store.cash(operationId, sum, method, "SALE", actor);
    return SaleResponse.from(repository.sale(operationId));
  }

  @Transactional
  public PurchaseResponse purchase(RequestPurchaseInsert request, String actor) {
    String operationId = request.operationId();
    var repository = store.repository();
    if (!store.begin(operationId, "PURCHASE", actor))
      return PurchaseResponse.from(repository.purchase(operationId));
    if (request.items() == null || request.items().isEmpty() || request.items().size() > 200)
      throw new IllegalArgumentException("Agregue productos.");

    repository.insertPurchase(
        operationId,
        StoreSupport.text(request.supplier(), 150),
        actor,
        AppTime.now());
    BigDecimal sum = BigDecimal.ZERO;
    for (var line : request.items()) {
      var product = store.product(line.productId());
      var quantity = store.quantity(product, line.quantity());
      var cost = StoreSupport.money(line.cost(), false);
      var subtotal = StoreSupport.total(quantity, cost);
      sum = sum.add(subtotal);
      var oldStock = StoreSupport.amount(product, "stock");
      var averageCost =
          oldStock
              .multiply(StoreSupport.amount(product, "cost"))
              .add(quantity.multiply(cost))
              .divide(oldStock.add(quantity), 4, RoundingMode.HALF_UP);
      repository.updateProductCost(line.productId(), averageCost);
      repository.insertPurchaseDetail(
          StoreSupport.id(),
          operationId,
          line.productId(),
          quantity,
          cost,
          subtotal);
      store.movement(line.productId(), quantity, "PURCHASE", operationId, actor);
    }
    repository.updatePurchaseTotal(operationId, sum);
    store.cash(operationId, sum.negate(), "CASH", "PURCHASE", actor);
    return PurchaseResponse.from(repository.purchase(operationId));
  }
}
