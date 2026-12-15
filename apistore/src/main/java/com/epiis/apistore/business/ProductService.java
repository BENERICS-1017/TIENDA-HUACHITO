package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestProductInsert;
import com.epiis.apistore.dto.request.RequestProductUpdate;
import com.epiis.apistore.dto.request.ProductSearchRequest;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.dto.response.ProductSearchPageResponse;
import com.epiis.apistore.repository.ProductSearchFilter;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {
  private final StoreSupport store;

  public ProductService(StoreSupport store) {
    this.store = store;
  }

  public List<ProductResponse> getAll(boolean admin) {
    return store.products().findByActiveTrueOrderByNameAsc().stream()
        .map(product -> ProductResponse.from(product, admin))
        .toList();
  }

  @Transactional(readOnly = true)
  public ProductSearchPageResponse search(ProductSearchRequest request, boolean admin) {
    if (request.getMinPrice() != null
        && request.getMaxPrice() != null
        && request.getMinPrice().compareTo(request.getMaxPrice()) > 0) {
      throw new IllegalArgumentException("El precio mínimo no puede superar al precio máximo.");
    }
    var filter =
        new ProductSearchFilter(
            request.getText(),
            request.getCategory(),
            request.getMinPrice(),
            request.getMaxPrice(),
            request.getInStock());
    var pageable = PageRequest.of(request.getPage(), request.getSize());
    var result = store.products().search(filter, pageable);
    return new ProductSearchPageResponse(
        result.getContent().stream()
            .map(product -> ProductResponse.from(product, admin))
            .toList(),
        result.getNumber(),
        result.getSize(),
        result.getTotalElements(),
        result.getTotalPages());
  }

  @Transactional
  public ProductResponse insert(RequestProductInsert request, String actor) {
    var repository = store.repository();
    repository.lock();
    String productId = StoreSupport.id();
    String unit = StoreSupport.text(request.unit(), 10);
    if (!Set.of("UNIT", "KG", "PACK", "BOX").contains(unit))
      throw new IllegalArgumentException("Unidad inválida.");
    BigDecimal stock =
        StoreSupport.decimal(request.stock(), unit.equals("KG") ? 3 : 0, true);
    String barcode =
        request.barcode() == null || request.barcode().isBlank()
            ? null
            : StoreSupport.text(request.barcode(), 80);

    repository.insertProduct(
        productId,
        StoreSupport.text(request.name(), 150),
        StoreSupport.text(request.category(), 80),
        unit,
        barcode,
        StoreSupport.money(request.price(), false),
        StoreSupport.money(request.cost(), true));
    if (stock.signum() > 0) store.movement(productId, stock, "INITIAL", null, actor);
    return ProductResponse.from(store.product(productId));
  }

  @Transactional
  public ProductResponse update(RequestProductUpdate request, String actor) {
    String operationId = request.operationId();
    if (!store.begin(operationId, "PRODUCT_UPDATE", actor))
      return ProductResponse.from(store.product(request.productId()));

    var current = store.product(request.productId());
    var price = StoreSupport.money(request.price(), false);
    var stock =
        StoreSupport.decimal(
            request.stock(), "KG".equals(current.get("unit")) ? 3 : 0, true);
    var adjustment = stock.subtract(StoreSupport.amount(current, "stock"));
    String reason = adjustment.signum() == 0 ? null : StoreSupport.text(request.reason(), 150);

    store.repository().updateProductPrice(request.productId(), price);
    if (adjustment.signum() != 0)
      store.movement(request.productId(), adjustment, reason, operationId, actor);
    return ProductResponse.from(store.product(request.productId()));
  }

  public ProductResponse updateImage(String productId, String imagePath) {
    store.product(productId);
    store.repository().updateProductImage(productId, imagePath);
    return ProductResponse.from(store.product(productId));
  }

  public void requireProduct(String productId) {
    store.product(productId);
  }
}
