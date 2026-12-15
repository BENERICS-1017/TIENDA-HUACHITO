package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestAdjustmentInsert;
import com.epiis.apistore.dto.request.RequestExpenseInsert;
import com.epiis.apistore.dto.response.CashMethodSummaryResponse;
import com.epiis.apistore.dto.response.CashMovementResponse;
import com.epiis.apistore.dto.response.CashSummaryResponse;
import com.epiis.apistore.dto.response.GrossProfitResponse;
import com.epiis.apistore.dto.response.HistoryResponse;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.dto.response.PurchaseResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.dto.response.SalesTotalResponse;
import com.epiis.apistore.dto.response.StockMovementResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryCashService {
  private final StoreSupport store;

  public InventoryCashService(StoreSupport store) {
    this.store = store;
  }

  @Transactional
  public ProductResponse adjust(RequestAdjustmentInsert request, String actor) {
    String operationId = request.operationId();
    if (!store.begin(operationId, "ADJUST", actor))
      return ProductResponse.from(store.product(request.productId()));
    var product = store.product(request.productId());
    if (request.quantity() == null)
      throw new IllegalArgumentException("Cantidad requerida.");
    var quantity = store.quantity(product, request.quantity().abs());
    if (request.quantity().signum() < 0) quantity = quantity.negate();
    if (StoreSupport.amount(product, "stock").add(quantity).signum() < 0)
      throw new IllegalArgumentException("Stock negativo.");
    store.movement(
        request.productId(),
        quantity,
        StoreSupport.text(request.reason(), 150),
        operationId,
        actor);
    return ProductResponse.from(store.product(request.productId()));
  }

  @Transactional
  public List<CashMovementResponse> registerExpense(RequestExpenseInsert request, String actor) {
    String operationId = request.operationId();
    var repository = store.repository();
    if (!store.begin(operationId, "EXPENSE", actor))
      return repository.cashMovementsForOperation(operationId).stream()
          .map(CashMovementResponse::from)
          .toList();
    store.cash(
        operationId,
        StoreSupport.money(request.amount(), false).negate(),
        StoreSupport.method(request.method(), false),
        StoreSupport.text(request.reason(), 150),
        actor);
    return repository.cashMovementsForOperation(operationId).stream()
        .map(CashMovementResponse::from)
        .toList();
  }

  public List<HistoryResponse> history(String name) {
    return switch (name) {
      case "sale" ->
          store
              .repository()
              .salesHistory()
              .stream()
              .map(SaleResponse::from)
              .map(response -> (HistoryResponse) response)
              .toList();
      case "purchase" ->
          store
              .repository()
              .purchasesHistory()
              .stream()
              .map(PurchaseResponse::from)
              .map(response -> (HistoryResponse) response)
              .toList();
      case "stock" ->
          store
              .repository()
              .stockHistory()
              .stream()
              .map(StockMovementResponse::from)
              .map(response -> (HistoryResponse) response)
              .toList();
      default -> throw new IllegalArgumentException("Historial inválido.");
    };
  }

  public CashSummaryResponse summary(String date) {
    var day = LocalDate.parse(date);
    var start = day.atStartOfDay();
    var end = day.plusDays(1).atStartOfDay();
    var repository = store.repository();
    return new CashSummaryResponse(
        repository
            .cashMethodsSummary(start, end)
            .stream()
            .map(CashMethodSummaryResponse::from)
            .toList(),
        SalesTotalResponse.from(repository.salesTotal(start, end)),
        GrossProfitResponse.from(repository.grossProfit(start, end)),
        repository
            .cashMovements(start, end)
            .stream()
            .map(CashMovementResponse::from)
            .toList());
  }
}
