package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestCustomerInsert;
import com.epiis.apistore.dto.response.CustomerResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomerService {
  private final StoreSupport store;

  public CustomerService(StoreSupport store) {
    this.store = store;
  }

  public List<CustomerResponse> getAll() {
    return store.customers().findByActiveTrueOrderByNameAsc().stream()
        .map(CustomerResponse::from)
        .toList();
  }

  @Transactional
  public CustomerResponse insert(RequestCustomerInsert request) {
    var repository = store.repository();
    repository.lock();
    String customerId = StoreSupport.id();
    repository.insertCustomer(
        customerId,
        StoreSupport.text(request.name(), 150),
        request.phone() == null
            ? null
            : request.phone().substring(0, Math.min(40, request.phone().length())));
    return CustomerResponse.from(store.customer(customerId));
  }
}
