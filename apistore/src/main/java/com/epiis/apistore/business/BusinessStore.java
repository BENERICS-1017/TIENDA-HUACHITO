package com.epiis.apistore.business;

import com.epiis.apistore.dto.request.RequestAdjustmentInsert;
import com.epiis.apistore.dto.request.RequestCustomerInsert;
import com.epiis.apistore.dto.request.RequestExpenseInsert;
import com.epiis.apistore.dto.request.RequestPaymentInsert;
import com.epiis.apistore.dto.request.RequestProductInsert;
import com.epiis.apistore.dto.request.RequestProductUpdate;
import com.epiis.apistore.dto.request.ProductSearchRequest;
import com.epiis.apistore.dto.request.RequestPurchaseInsert;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.dto.response.CashMovementResponse;
import com.epiis.apistore.dto.response.CashSummaryResponse;
import com.epiis.apistore.dto.response.CustomerResponse;
import com.epiis.apistore.dto.response.CreditAccountResponse;
import com.epiis.apistore.dto.response.HistoryResponse;
import com.epiis.apistore.dto.response.PaymentResponse;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.dto.response.ProductSearchPageResponse;
import com.epiis.apistore.dto.response.PurchaseResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.dto.response.TopProductResponse;
import com.epiis.apistore.repository.RepositoryCustomer;
import com.epiis.apistore.repository.RepositoryProduct;
import com.epiis.apistore.repository.RepositoryStore;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class BusinessStore {
  private final ProductService productService;
  private final CustomerService customerService;
  private final SalesService salesService;
  private final CreditService creditService;
  private final InventoryCashService inventoryCashService;

  @Autowired
  public BusinessStore(
      ProductService productService,
      CustomerService customerService,
      SalesService salesService,
      CreditService creditService,
      InventoryCashService inventoryCashService) {
    this.productService = productService;
    this.customerService = customerService;
    this.salesService = salesService;
    this.creditService = creditService;
    this.inventoryCashService = inventoryCashService;
  }

  public BusinessStore(
      RepositoryStore repository,
      RepositoryProduct products,
      RepositoryCustomer customers) {
    var support = new StoreSupport(repository, products, customers);
    this.productService = new ProductService(support);
    this.customerService = new CustomerService(support);
    this.salesService = new SalesService(support);
    this.creditService = new CreditService(support);
    this.inventoryCashService = new InventoryCashService(support);
  }

  public List<ProductResponse> products(boolean admin) {
    return productService.getAll(admin);
  }

  public ProductSearchPageResponse searchProducts(ProductSearchRequest request, boolean admin) {
    return productService.search(request, admin);
  }

  public List<CustomerResponse> customers() {
    return customerService.getAll();
  }

  public ProductResponse insertProduct(RequestProductInsert request, String actor) {
    return productService.insert(request, actor);
  }

  public ProductResponse updateProduct(RequestProductUpdate request, String actor) {
    return productService.update(request, actor);
  }

  public ProductResponse updateProductImage(String productId, String imagePath) {
    return productService.updateImage(productId, imagePath);
  }

  public void requireProduct(String productId) {
    productService.requireProduct(productId);
  }

  public CustomerResponse insertCustomer(RequestCustomerInsert request) {
    return customerService.insert(request);
  }

  public SaleResponse sale(RequestSaleInsert request, String actor) {
    return salesService.sell(request, actor);
  }

  public List<TopProductResponse> topProducts() {
    return salesService.topProducts();
  }

  public PurchaseResponse purchase(RequestPurchaseInsert request, String actor) {
    return salesService.purchase(request, actor);
  }

  public PaymentResponse payment(RequestPaymentInsert request, String actor) {
    return creditService.registerPayment(request, actor);
  }

  public ProductResponse adjust(RequestAdjustmentInsert request, String actor) {
    return inventoryCashService.adjust(request, actor);
  }

  public List<CashMovementResponse> expense(RequestExpenseInsert request, String actor) {
    return inventoryCashService.registerExpense(request, actor);
  }

  public CreditAccountResponse credit(String customerId) {
    return creditService.getAccount(customerId);
  }

  public List<HistoryResponse> history(String name) {
    return inventoryCashService.history(name);
  }

  public CashSummaryResponse summary(String date) {
    return inventoryCashService.summary(date);
  }
}
