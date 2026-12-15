package com.epiis.apistore.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.epiis.apistore.dto.request.RequestAdjustmentInsert;
import com.epiis.apistore.dto.request.RequestCustomerInsert;
import com.epiis.apistore.dto.request.RequestExpenseInsert;
import com.epiis.apistore.dto.request.RequestPaymentInsert;
import com.epiis.apistore.dto.request.RequestProductInsert;
import com.epiis.apistore.dto.request.RequestProductUpdate;
import com.epiis.apistore.dto.request.RequestPurchaseInsert;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.entity.EntityProduct;
import com.epiis.apistore.repository.RepositoryCustomer;
import com.epiis.apistore.repository.RepositoryProduct;
import com.epiis.apistore.repository.RepositoryStore;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class BusinessStoreTest {
  @Mock private RepositoryStore store;
  @Mock private RepositoryProduct productRepository;
  @Mock private RepositoryCustomer customerRepository;

  private BusinessStore business;

  @BeforeEach
  void setUp() {
    business = new BusinessStore(store, productRepository, customerRepository);
  }

  @Test
  void productsExposeCostOnlyToAdministrators() {
    var product = new EntityProduct();
    product.id = "p1";
    product.name = "Arroz";
    product.category = "Abarrotes";
    product.unit = "KG";
    product.barcode = null;
    product.price = decimal("4.25");
    product.cost = decimal("3.10");
    product.stock = decimal("8");
    product.active = true;
    when(productRepository.findByActiveTrueOrderByNameAsc()).thenReturn(List.of(product));

    var adminProduct = business.products(true).getFirst();
    assertEquals("Arroz", adminProduct.name());
    assertEquals(decimal("3.10"), adminProduct.cost());
    var publicProduct = business.products(false).getFirst();
    assertEquals("Arroz", publicProduct.name());
    assertNull(publicProduct.cost());
    assertFalse(new ObjectMapper().valueToTree(publicProduct).has("cost"));
    assertEquals(List.of(), business.customers());
  }

  @Test
  void insertsProductAndRecordsInitialStock() {
    var request =
        new RequestProductInsert(
            "  Arroz  ", "Abarrotes", "UNIT", "  ", decimal("4.50"), decimal("3.00"), decimal("5"));
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"));

    business.insertProduct(request, "admin");

    verify(store)
        .insertProduct(
            anyString(),
            eq("Arroz"),
            eq("Abarrotes"),
            eq("UNIT"),
            eq(null),
            eq(decimal("4.50")),
            eq(decimal("3.00")));
    verify(store)
        .insertStockMovement(
            anyString(),
            any(),
            eq(decimal("5")),
            eq("INITIAL"),
            eq(null),
            eq("admin"),
            any());
  }

  @Test
  void rejectsInvalidProductUnitAndPrice() {
    var invalidUnit =
        new RequestProductInsert(
            "Arroz", "Abarrotes", "BAG", null, decimal("4"), decimal("2"), decimal("1"));
    var unitException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.insertProduct(invalidUnit, "admin"));
    assertEquals(IllegalArgumentException.class, unitException.getClass());

    var invalidPrice =
        new RequestProductInsert(
            "Arroz", "Abarrotes", "UNIT", null, BigDecimal.ZERO, decimal("2"), BigDecimal.ZERO);
    var priceException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.insertProduct(invalidPrice, "admin"));
    assertEquals(IllegalArgumentException.class, priceException.getClass());
  }

  @Test
  void updatesProductPriceAndRecordsTheDifferenceToTheTargetStock() {
    var operation = "d25d9330-78dc-4726-94b0-dbdc3a4cf93c";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"))
        .thenReturn(productRow("UNIT", "14"));

    business.updateProduct(
        new RequestProductUpdate(
            operation, "p1", decimal("5.25"), decimal("14"), "Conteo físico"),
        "admin");

    verify(store).updateProductPrice("p1", decimal("5.25"));
    verify(store)
        .increaseStock("p1", decimal("4"));
    verify(store)
        .insertStockMovement(
            anyString(),
            eq("p1"),
            eq(decimal("4")),
            eq("Conteo físico"),
            eq(operation),
            eq("admin"),
            any());
  }

  @Test
  void allowsPriceOnlyUpdatesAndRejectsNegativeTargetStock() {
    var operation = "02ba1e29-9854-4898-8a2f-d6384e92d310";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"))
        .thenReturn(productRow("UNIT", "10"));

    business.updateProduct(
        new RequestProductUpdate(operation, "p1", decimal("5.25"), decimal("10"), null), "admin");

    verify(store, never())
        .insertStockMovement(
            anyString(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any());
    var negativeStockRequest =
        new RequestProductUpdate(
            "1cdb4e53-744e-44df-a588-10ea45b4e121",
            "p1",
            decimal("5.25"),
            decimal("-1"),
            null);
    var exception =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.updateProduct(negativeStockRequest, "admin"));
    assertEquals(IllegalArgumentException.class, exception.getClass());
  }

  @Test
  void rejectsMissingBlankOversizedAndInvalidProductValues() {
    var invalidProducts =
        List.of(
            new RequestProductInsert(
                null, "Abarrotes", "UNIT", null, decimal("4"), decimal("2"), BigDecimal.ZERO),
            new RequestProductInsert(
                " ", "Abarrotes", "UNIT", null, decimal("4"), decimal("2"), BigDecimal.ZERO),
            new RequestProductInsert(
                "x".repeat(151),
                "Abarrotes",
                "UNIT",
                null,
                decimal("4"),
                decimal("2"),
                BigDecimal.ZERO),
            new RequestProductInsert(
                "Arroz", "Abarrotes", "UNIT", null, null, decimal("2"), BigDecimal.ZERO),
            new RequestProductInsert(
                "Arroz", "Abarrotes", "UNIT", null, decimal("-1"), decimal("2"), BigDecimal.ZERO),
            new RequestProductInsert(
                "Arroz",
                "Abarrotes",
                "UNIT",
                null,
                decimal("1.001"),
                decimal("2"),
                BigDecimal.ZERO),
            new RequestProductInsert(
                "Arroz",
                "Abarrotes",
                "UNIT",
                null,
                decimal("100000000"),
                decimal("2"),
                BigDecimal.ZERO),
            new RequestProductInsert(
                "Arroz", "Abarrotes", "KG", null, decimal("4"), decimal("2"), decimal("-1")));

    for (var request : invalidProducts) {
      var exception =
          assertThrows(
              IllegalArgumentException.class,
              () -> business.insertProduct(request, "admin"));
      assertEquals(IllegalArgumentException.class, exception.getClass());
    }
  }

  @Test
  void insertsWeightedProductsWithBarcodeAndZeroInitialStock() {
    when(store.activeProduct(anyString())).thenReturn(productRow("KG", "0"));
    var request =
        new RequestProductInsert(
            "Manzana", "Frutas", "KG", "123456", decimal("4.50"), decimal("3"), BigDecimal.ZERO);

    business.insertProduct(request, "admin");

    verify(store)
        .insertProduct(
            anyString(),
            any(),
            any(),
            eq("KG"),
            eq("123456"),
            eq(decimal("4.50")),
            eq(decimal("3.00")));
    verify(store, never())
        .insertStockMovement(
            anyString(),
            any(),
            any(),
            any(),
            any(),
            any(),
            any());
  }

  @Test
  void insertsCustomerWithBoundedPhoneAndTrimmedName() {
    business.insertCustomer(
        new RequestCustomerInsert("  Ana  ", "123456789012345678901234567890123456789012"));

    verify(store)
        .insertCustomer(
            anyString(),
            eq("Ana"),
            eq("1234567890123456789012345678901234567890"));
  }

  @Test
  void insertsCustomerWithoutOptionalPhone() {
    business.insertCustomer(new RequestCustomerInsert("Ana", null));

    verify(store).insertCustomer(anyString(), eq("Ana"), eq(null));
  }

  @Test
  void acceptsCreditSalesAndRejectsUnsupportedMethodsOrItemCounts() {
    var operation = "d29710c2-9ecb-45d0-983c-616327844071";
    var customer = new HashMap<String, Object>();
    customer.put("id", "c1");
    customer.put("balance", decimal("0"));
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeCustomer(anyString()))
        .thenReturn(customer);
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"));
    when(store.sale(anyString()))
        .thenReturn(Map.of("id", operation));

    var creditSale =
        new RequestSaleInsert(
            operation, "c1", "CREDIT", List.of(new RequestSaleInsert.Line("p1", decimal("1"))));
    business.sale(creditSale, "cashier");
    verify(store)
        .increaseCustomerBalance("c1", decimal("4.25"));

    var missingMethodRequest =
        new RequestSaleInsert(
            "d90f0bd1-efdd-47f6-8a22-dfd1e426af66", null, null, List.of());
    var missingMethodException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(missingMethodRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, missingMethodException.getClass());

    var nullLinesRequest =
        new RequestSaleInsert("e94d65c9-201e-44e4-b7b9-c8183ced3f09", null, "CASH", null);
    var nullLinesException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(nullLinesRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, nullLinesException.getClass());

    var emptyLinesRequest =
        new RequestSaleInsert(
            "9364f133-2c77-46a1-8c8c-ac51d96c2017", null, "CASH", List.of());
    var emptyLinesException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(emptyLinesRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, emptyLinesException.getClass());

    var tooManyItems =
        java.util.Collections.nCopies(201, new RequestSaleInsert.Line("p1", decimal("1")));
    var tooManyItemsRequest =
        new RequestSaleInsert(
            "2b0176e9-e796-40b1-a848-a3bf1791a553", null, "CASH", tooManyItems);
    var tooManyItemsException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(tooManyItemsRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, tooManyItemsException.getClass());
  }

  @Test
  void recordsCashSaleAndReturnsExistingSaleOnIdempotentRetry() {
    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    var row = productRow("UNIT", "10");
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString())).thenReturn(row);
    when(store.sale(anyString()))
        .thenReturn(Map.of("id", operation));

    var request =
        new RequestSaleInsert(
            operation, null, "CASH", List.of(new RequestSaleInsert.Line("p1", decimal("2"))));
    business.sale(request, "cashier");

    verify(store)
        .insertCashMovement(
            anyString(),
            eq(operation),
            eq(decimal("8.50")),
            eq("CASH"),
            eq("SALE"),
            eq("cashier"),
            any());
    verify(store)
        .increaseStock("p1", decimal("-2"));

    when(store.operations(anyString()))
        .thenReturn(List.of(Map.of("type", "SALE", "actor", "cashier")));
    assertEquals(operation, business.sale(request, "cashier").id());
  }

  @Test
  void rejectsInvalidSaleRequestsAndInsufficientStock() {
    var invalidOperation = new RequestSaleInsert("not-a-uuid", null, "CASH", List.of());
    var operationException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(invalidOperation, "cashier"));
    assertEquals(IllegalArgumentException.class, operationException.getClass());

    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "1"));
    var request =
        new RequestSaleInsert(
            operation, null, "CASH", List.of(new RequestSaleInsert.Line("p1", decimal("2"))));
    var stockException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.sale(request, "cashier"));
    assertEquals(IllegalArgumentException.class, stockException.getClass());
  }

  @Test
  void recordsPurchaseAndUpdatesWeightedAverageCost() {
    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"));
    when(store.purchase(anyString()))
        .thenReturn(Map.of("id", operation));

    business.purchase(
        new RequestPurchaseInsert(
            operation,
            "Proveedor",
            List.of(new RequestPurchaseInsert.Line("p1", decimal("2"), decimal("5")))),
        "admin");

    verify(store)
        .updateProductCost("p1", decimal("3.3333"));
    verify(store)
        .insertCashMovement(
            anyString(),
            eq(operation),
            eq(decimal("-10.00")),
            eq("CASH"),
            eq("PURCHASE"),
            eq("admin"),
            any());
  }

  @Test
  void rejectsPurchasesWithoutItemsOrWithTooManyLines() {
    when(store.operations(anyString()))
        .thenReturn(List.of());
    var nullItemsRequest =
        new RequestPurchaseInsert(
            "bb641425-c172-4ca3-8ee8-44ab1a06aa92", "Proveedor", null);
    var nullItemsException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.purchase(nullItemsRequest, "admin"));
    assertEquals(IllegalArgumentException.class, nullItemsException.getClass());

    var emptyItemsRequest =
        new RequestPurchaseInsert(
            "f849dc2f-83bd-44e9-8be3-8fa327be9ac2", "Proveedor", List.of());
    var emptyItemsException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.purchase(emptyItemsRequest, "admin"));
    assertEquals(IllegalArgumentException.class, emptyItemsException.getClass());

    var tooManyItems =
        java.util.Collections.nCopies(
            201, new RequestPurchaseInsert.Line("p1", decimal("1"), decimal("2")));
    var tooManyItemsRequest =
        new RequestPurchaseInsert(
            "6903e4c4-b0e6-41f3-987d-4cfd67f425b6", "Proveedor", tooManyItems);
    var tooManyItemsException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.purchase(tooManyItemsRequest, "admin"));
    assertEquals(IllegalArgumentException.class, tooManyItemsException.getClass());
  }

  @Test
  void recordsPaymentsAndRejectsAmountsAboveBalance() {
    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    var customer = new HashMap<String, Object>();
    customer.put("id", "c1");
    customer.put("balance", decimal("20"));
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeCustomer(anyString()))
        .thenReturn(customer);
    when(store.payment(anyString()))
        .thenReturn(Map.of("id", operation));

    business.payment(
        new RequestPaymentInsert(operation, "c1", decimal("5"), "TRANSFER"), "cashier");

    verify(store)
        .decreaseCustomerBalance("c1", decimal("5.00"));
    verify(store)
        .insertPayment(
            eq(operation),
            eq("c1"),
            eq(decimal("5.00")),
            eq("TRANSFER"),
            eq(decimal("15.00")),
            eq("cashier"),
            any());

    customer.put("balance", decimal("2"));
    var excessive =
        new RequestPaymentInsert(
            "c21c693d-3328-4fa0-a5e0-a8d09474e95a", "c1", decimal("5"), "CASH");
    when(store.operations(anyString()))
        .thenReturn(List.of());
    var excessiveException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.payment(excessive, "cashier"));
    assertEquals(IllegalArgumentException.class, excessiveException.getClass());
  }

  @Test
  void rejectsUnsupportedPaymentMethods() {
    when(store.operations(anyString()))
        .thenReturn(List.of());
    var customer = new HashMap<String, Object>();
    customer.put("id", "c1");
    customer.put("balance", decimal("20"));
    when(store.activeCustomer(anyString()))
        .thenReturn(customer);

    var missingMethodRequest =
        new RequestPaymentInsert(
            "370fca27-c525-4223-896c-ea4eb2623b17", "c1", decimal("1"), null);
    var missingMethodException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.payment(missingMethodRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, missingMethodException.getClass());

    var unsupportedMethodRequest =
        new RequestPaymentInsert(
            "0427d254-2c9f-49fd-b87c-54312e88956e", "c1", decimal("1"), "CREDIT");
    var unsupportedMethodException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.payment(unsupportedMethodRequest, "cashier"));
    assertEquals(IllegalArgumentException.class, unsupportedMethodException.getClass());
  }

  @Test
  void adjustsInventoryInBothDirectionsAndRejectsNegativeStock() {
    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("KG", "10"));

    business.adjust(
        new RequestAdjustmentInsert(operation, "p1", decimal("-2.5"), "Merma"), "admin");

    verify(store)
        .insertStockMovement(
            anyString(),
            eq("p1"),
            eq(decimal("-2.500")),
            eq("Merma"),
            eq(operation),
            eq("admin"),
            any());

    var invalid =
        new RequestAdjustmentInsert(
            "a22d7a47-ae42-4bc6-8a0d-239fe269e83a", "p1", decimal("-20"), "Merma");
    var negativeStockException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.adjust(invalid, "admin"));
    assertEquals(IllegalArgumentException.class, negativeStockException.getClass());
  }

  @Test
  void allowsPositiveAdjustmentsAndRequiresAQuantity() {
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.activeProduct(anyString()))
        .thenReturn(productRow("UNIT", "10"));

    var missingQuantityRequest =
        new RequestAdjustmentInsert(
            "e54bf10c-1aa4-49e4-a08b-f0f926aa94c2", "p1", null, "Conteo");
    var missingQuantityException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.adjust(missingQuantityRequest, "admin"));
    assertEquals(IllegalArgumentException.class, missingQuantityException.getClass());
    business.adjust(
        new RequestAdjustmentInsert(
            "92a84bcb-4c31-47fd-80e9-87737a96bcf4", "p1", decimal("2"), "Conteo"),
        "admin");

    verify(store)
        .insertStockMovement(
            anyString(),
            eq("p1"),
            eq(decimal("2")),
            eq("Conteo"),
            eq("92a84bcb-4c31-47fd-80e9-87737a96bcf4"),
            eq("admin"),
            any());
  }

  @Test
  void recordsExpensesAndSupportsHistoryTypes() {
    var operation = "45b5d445-0607-4e31-b008-9b5eed19b1bd";
    when(store.operations(anyString()))
        .thenReturn(List.of());
    when(store.cashMovementsForOperation(anyString()))
        .thenReturn(List.of());
    when(store.salesHistory()).thenReturn(List.of());
    when(store.purchasesHistory()).thenReturn(List.of());
    when(store.stockHistory()).thenReturn(List.of());
    business.expense(new RequestExpenseInsert(operation, decimal("12"), "CASH", "Luz"), "admin");

    verify(store)
        .insertCashMovement(
            anyString(),
            eq(operation),
            eq(decimal("-12.00")),
            eq("CASH"),
            eq("Luz"),
            eq("admin"),
            any());

    business.history("sale");
    business.history("purchase");
    business.history("stock");
    var historyException =
        assertThrows(
            IllegalArgumentException.class,
            () -> business.history("unknown"));
    assertEquals(IllegalArgumentException.class, historyException.getClass());
  }

  @Test
  void returnsCustomerCreditAndDailySummary() {
    var customer =
        Map.<String, Object>of(
            "id", "c1",
            "name", "Ana",
            "balance", decimal("20"),
            "active", true);
    var detail =
        Map.<String, Object>of(
            "id", "d1",
            "sale_id", "s1",
            "product_id", "p1",
            "quantity", decimal("1"),
            "price", decimal("5"),
            "cost", decimal("3"),
            "subtotal", decimal("5"),
            "name", "Arroz",
            "unit", "KG",
            "image_path", "arroz.png");
    when(store.activeCustomer(anyString()))
        .thenReturn(customer);
    when(store.salesForCustomer(anyString()))
        .thenReturn(List.of());
    when(store.saleDetailsForCustomer(anyString())).thenReturn(List.of(detail));
    when(store.paymentsForCustomer(anyString()))
        .thenReturn(List.of());
    var account = business.credit("c1");
    assertEquals(decimal("20"), account.customer().balance());
    assertEquals("KG", account.details().getFirst().unit());
    assertEquals(
        "/api/product-images/arroz.png", account.details().getFirst().imageUrl());

    when(store.cashMethodsSummary(any(), any())).thenReturn(List.of());
    when(store.salesTotal(any(), any()))
        .thenReturn(Map.of("total", decimal("0")));
    when(store.grossProfit(any(), any()))
        .thenReturn(Map.of("gross", decimal("0")));
    when(store.cashMovements(any(), any()))
        .thenReturn(List.of());
    var summary = business.summary("2026-11-26");
    assertEquals(decimal("0"), summary.sales().total());
    assertEquals(decimal("0"), summary.profit().gross());
  }

  private static BigDecimal decimal(String value) {
    return new BigDecimal(value);
  }

  private static Map<String, Object> productRow(String unit, String stock) {
    return Map.of(
        "id",
        "p1",
        "name",
        "Arroz",
        "unit",
        unit,
        "stock",
        decimal(stock),
        "price",
        decimal("4.25"),
        "cost",
        decimal("3.00"));
  }
}
