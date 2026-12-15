package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestPaymentInsert;
import com.epiis.apistore.dto.response.CreditAccountResponse;
import com.epiis.apistore.dto.response.CustomerResponse;
import com.epiis.apistore.dto.response.PaymentResponse;
import com.epiis.apistore.dto.response.SaleDetailResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.helper.AppTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CreditService {
  private final StoreSupport store;

  public CreditService(StoreSupport store) {
    this.store = store;
  }

  @Transactional
  public PaymentResponse registerPayment(RequestPaymentInsert request, String actor) {
    String operationId = request.operationId();
    var repository = store.repository();
    if (!store.begin(operationId, "PAYMENT", actor))
      return PaymentResponse.from(repository.payment(operationId));

    var customer = store.customer(request.customerId());
    var amount = StoreSupport.money(request.amount(), false);
    String method = StoreSupport.method(request.method(), false);
    var balance = StoreSupport.amount(customer, "balance");
    if (amount.compareTo(balance) > 0)
      throw new IllegalArgumentException("El pago supera la deuda pendiente.");
    repository.decreaseCustomerBalance(request.customerId(), amount);
    repository.insertPayment(
        operationId,
        request.customerId(),
        amount,
        method,
        balance.subtract(amount),
        actor,
        AppTime.now());
    store.cash(operationId, amount, method, "CREDIT_PAYMENT", actor);
    return PaymentResponse.from(repository.payment(operationId));
  }

  public CreditAccountResponse getAccount(String customerId) {
    var customer = store.customer(customerId);
    var repository = store.repository();
    return new CreditAccountResponse(
        CustomerResponse.from(customer),
        repository
            .salesForCustomer(customerId)
            .stream()
            .map(SaleResponse::from)
            .toList(),
        repository
            .saleDetailsForCustomer(customerId)
            .stream()
            .map(SaleDetailResponse::from)
            .toList(),
        repository
            .paymentsForCustomer(customerId)
            .stream()
            .map(PaymentResponse::from)
            .toList());
  }
}
