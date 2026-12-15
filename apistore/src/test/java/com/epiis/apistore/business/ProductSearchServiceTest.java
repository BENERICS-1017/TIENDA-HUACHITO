package com.epiis.apistore.business;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

import com.epiis.apistore.dto.request.ProductSearchRequest;
import com.epiis.apistore.repository.RepositoryCustomer;
import com.epiis.apistore.repository.RepositoryProduct;
import com.epiis.apistore.repository.RepositoryStore;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ProductSearchServiceTest {
  @Test
  void rejectsAnInvertedPriceRangeBeforeQueryingTheRepository() {
    var store =
        new StoreSupport(
            mock(RepositoryStore.class),
            mock(RepositoryProduct.class),
            mock(RepositoryCustomer.class));
    var service = new ProductService(store);
    var request = new ProductSearchRequest();
    request.setMinPrice(new BigDecimal("10.00"));
    request.setMaxPrice(new BigDecimal("1.00"));

    assertThrows(IllegalArgumentException.class, () -> service.search(request, false));
  }
}
