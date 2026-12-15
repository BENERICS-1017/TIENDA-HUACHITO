package com.epiis.apistore.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.epiis.apistore.business.BusinessStore;
import com.epiis.apistore.business.ProductImageStorage;
import com.epiis.apistore.dto.request.RequestAdjustmentInsert;
import com.epiis.apistore.dto.request.RequestCustomerInsert;
import com.epiis.apistore.dto.request.RequestExpenseInsert;
import com.epiis.apistore.dto.request.RequestPaymentInsert;
import com.epiis.apistore.dto.request.RequestProductInsert;
import com.epiis.apistore.dto.request.RequestProductUpdate;
import com.epiis.apistore.dto.request.ProductSearchRequest;
import com.epiis.apistore.dto.request.RequestPurchaseInsert;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.dto.response.CashMethodSummaryResponse;
import com.epiis.apistore.dto.response.CashMovementResponse;
import com.epiis.apistore.dto.response.CashSummaryResponse;
import com.epiis.apistore.dto.response.CustomerResponse;
import com.epiis.apistore.dto.response.CreditAccountResponse;
import com.epiis.apistore.dto.response.GrossProfitResponse;
import com.epiis.apistore.dto.response.HistoryResponse;
import com.epiis.apistore.dto.response.PaymentResponse;
import com.epiis.apistore.dto.response.ProductResponse;
import com.epiis.apistore.dto.response.ProductSearchPageResponse;
import com.epiis.apistore.dto.response.PurchaseResponse;
import com.epiis.apistore.dto.response.SaleResponse;
import com.epiis.apistore.dto.response.SalesTotalResponse;
import com.epiis.apistore.dto.response.StockMovementResponse;
import com.epiis.apistore.generic.ResponseGeneric;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

class ControllerTest {
  private BusinessStore business;
  private UsernamePasswordAuthenticationToken admin;
  private UsernamePasswordAuthenticationToken cashier;

  @BeforeEach
  void setUp() {
    business = mock(BusinessStore.class);
    admin =
        new UsernamePasswordAuthenticationToken(
            "admin", "n/a", List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    cashier =
        new UsernamePasswordAuthenticationToken(
            "cashier", "n/a", List.of(new SimpleGrantedAuthority("ROLE_USER")));
  }

  @Test
  void productControllerUsesRoleAndWrapsResponses() {
    var product =
        new ProductResponse("p1", "Arroz", "Abarrotes", "UNIT", null, null, null, null, true, null);
    var controller = new ProductController(business, mock(ProductImageStorage.class));
    when(business.products(true)).thenReturn(List.of(product));
    when(business.products(false)).thenReturn(List.of(product));
    when(business.insertProduct(any(RequestProductInsert.class), anyString())).thenReturn(product);
    when(business.updateProduct(any(RequestProductUpdate.class), anyString())).thenReturn(product);
    var searchResult = new ProductSearchPageResponse(List.of(product), 0, 20, 1, 1);
    when(business.searchProducts(any(ProductSearchRequest.class), org.mockito.ArgumentMatchers.anyBoolean()))
        .thenReturn(searchResult);

    assertEquals(List.of(product), controller.products(admin).data());
    assertEquals(List.of(product), controller.products(cashier).data());
    assertEquals(searchResult, controller.searchProducts(new ProductSearchRequest(), admin).data());
    verify(business).searchProducts(any(ProductSearchRequest.class), org.mockito.ArgumentMatchers.eq(true));
    assertEquals(
        product,
        controller
            .insertProduct(
                new RequestProductInsert("A", "B", "UNIT", null, null, null, null), admin)
            .data());
    verify(business)
        .insertProduct(any(RequestProductInsert.class), org.mockito.ArgumentMatchers.eq("admin"));
    assertEquals(
        product,
        controller
            .updateProduct(
                new RequestProductUpdate("op", "p1", null, null, null), admin)
            .data());
    verify(business)
        .updateProduct(any(RequestProductUpdate.class), org.mockito.ArgumentMatchers.eq("admin"));
  }

  @Test
  void uploadsProductImagesOnlyAfterConfirmingTheProductExists() {
    var product =
        new ProductResponse(
            "p1", "Arroz", "Abarrotes", "UNIT", null, null, null, null, true, "/api/product-images/p1.jpg");
    var imageStorage = mock(ProductImageStorage.class);
    var image =
        new MockMultipartFile("image", "arroz.png", "image/png", new byte[] {1, 2, 3});
    var controller = new ProductController(business, imageStorage);
    when(imageStorage.save("p1", image)).thenReturn("p1.jpg");
    when(business.updateProductImage("p1", "p1.jpg")).thenReturn(product);

    assertEquals(product, controller.uploadProductImage("p1", image).data());
    verify(business).requireProduct("p1");
    verify(imageStorage).save("p1", image);
    verify(business).updateProductImage("p1", "p1.jpg");
  }

  @Test
  void customerControllerReturnsAndInsertsCustomers() {
    var customer = new CustomerResponse("c1", "Ana", null, null, true);
    var customers = List.of(customer);
    when(business.customers()).thenReturn(customers);
    when(business.insertCustomer(any(RequestCustomerInsert.class)))
        .thenReturn(customer);
    var controller = new CustomerController(business);

    assertEquals(customers, controller.customers().data());
    assertEquals(
        customers.getFirst(),
        controller.insertCustomer(new RequestCustomerInsert("Ana", null)).data());
  }

  @Test
  void salesAndPurchasesExposeInsertAndHistoryOperations() {
    var sale = new SaleResponse("sale1", null, "CASH", null, null, null);
    var purchase = new PurchaseResponse("purchase1", "supplier", null, null, null);
    when(business.sale(any(RequestSaleInsert.class), anyString())).thenReturn(sale);
    when(business.purchase(any(RequestPurchaseInsert.class), anyString())).thenReturn(purchase);
    when(business.history("sale")).thenReturn(List.of(sale));
    when(business.history("purchase")).thenReturn(List.of(purchase));

    var saleController = new SaleController(business);
    assertEquals(
        sale,
        saleController.sale(new RequestSaleInsert("op", null, "CASH", List.of()), cashier).data());
    assertEquals(List.of(sale), saleController.history().data());

    var purchaseController = new PurchaseController(business);
    assertEquals(
        purchase,
        purchaseController
            .purchase(new RequestPurchaseInsert("op", "supplier", List.of()), admin)
            .data());
    assertEquals(List.of(purchase), purchaseController.history().data());
  }

  @Test
  void creditControllerReturnsPaymentsAndCustomerAccount() {
    var payment = new PaymentResponse("p1", "c1", null, "CASH", null, null, null);
    var account = new CreditAccountResponse(
        new CustomerResponse("c1", "Ana", null, null, true), List.of(), List.of(), List.of());
    when(business.payment(any(RequestPaymentInsert.class), anyString())).thenReturn(payment);
    when(business.credit("c1")).thenReturn(account);
    var controller = new CreditController(business);

    assertEquals(
        payment,
        controller.payment(new RequestPaymentInsert("op", "c1", null, "CASH"), cashier).data());
    assertEquals(account, controller.credit("c1").data());
  }

  @Test
  void inventoryAndCashControllersDelegateToBusiness() {
    var adjustment =
        new ProductResponse("p1", "Arroz", "Abarrotes", "UNIT", null, null, null, null, true, null);
    var result =
        new StockMovementResponse("m1", "p1", null, "Conteo", "op", "admin", null, "Arroz");
    when(business.adjust(any(RequestAdjustmentInsert.class), anyString())).thenReturn(adjustment);
    when(business.history("stock")).thenReturn(List.<HistoryResponse>of(result));
    var movement = new CashMovementResponse("m1", "op", null, "CASH", "Luz", "admin", null);
    var summary = new CashSummaryResponse(
        List.of(new CashMethodSummaryResponse("CASH", null, null, null)),
        new SalesTotalResponse(null),
        new GrossProfitResponse(null),
        List.of(movement));
    when(business.expense(any(RequestExpenseInsert.class), anyString()))
        .thenReturn(List.of(movement));
    when(business.summary("2026-11-26")).thenReturn(summary);

    var inventory = new InventoryController(business);
    assertEquals(
        adjustment,
        inventory.adjust(new RequestAdjustmentInsert("op", "p1", null, "reason"), admin).data());
    assertEquals(List.of(result), inventory.history().data());

    var cash = new CashController(business);
    assertEquals(
        List.of(movement),
        cash.expense(new RequestExpenseInsert("op", null, "CASH", "reason"), admin).data());
    assertEquals(summary, cash.summary("2026-11-26").data());
  }

  @Test
  void healthAndExceptionHandlersReturnExpectedStatuses() {
    assertEquals(Map.of("status", "UP"), new GeneralController().health());

    var helper = new ControllerResponseHelper();
    var invalid = helper.invalid(new IllegalArgumentException("Invalid input"));
    assertEquals(HttpStatus.BAD_REQUEST, invalid.getStatusCode());
    assertEquals(List.of("Invalid input"), ((ResponseGeneric<?>) invalid.getBody()).listMessage());

    var conflict = helper.conflict();
    assertEquals(HttpStatus.CONFLICT, conflict.getStatusCode());
    assertEquals(
        List.of("Registro duplicado o datos fuera de los límites permitidos."),
        ((ResponseGeneric<?>) conflict.getBody()).listMessage());
  }
}
