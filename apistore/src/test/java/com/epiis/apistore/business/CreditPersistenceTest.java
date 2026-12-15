package com.epiis.apistore.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.epiis.apistore.dto.request.RequestCustomerInsert;
import com.epiis.apistore.dto.request.RequestPaymentInsert;
import com.epiis.apistore.dto.request.RequestProductInsert;
import com.epiis.apistore.dto.request.RequestSaleInsert;
import com.epiis.apistore.repository.RepositoryStore;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@DataJpaTest(
    showSql = false,
    properties = {
      "spring.datasource.url=jdbc:h2:mem:store_credit_it;MODE=MariaDB;"
          + "DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
      "spring.datasource.username=sa",
      "spring.datasource.password=",
      "spring.datasource.driver-class-name=org.h2.Driver",
      "spring.jpa.hibernate.ddl-auto=none",
      "spring.sql.init.mode=never"
    })
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
  RepositoryStore.class,
  StoreSupport.class,
  ProductService.class,
  CustomerService.class,
  SalesService.class,
  CreditService.class,
  InventoryCashService.class
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class CreditPersistenceTest {
  private static final String TEST_DATABASE_URL = "jdbc:h2:mem:store_credit_it";
  private static final String ACTOR = "cashier-credit-test";
  private static final String CASH_CONSTRAINT = "credit_test_cash_limit";

  @Autowired private DataSource dataSource;
  @Autowired private JdbcTemplate jdbc;
  @Autowired private ProductService products;
  @Autowired private CustomerService customers;
  @Autowired private SalesService sales;
  @Autowired private CreditService credits;
  @Autowired private InventoryCashService inventory;

  private String customerId;
  private String productId;

  @BeforeEach
  void setUp() throws SQLException {
    assertFalse(
        TransactionSynchronizationManager.isActualTransactionActive(),
        "Each service must own its transaction; the test must not supply one.");
    var schema = new FileSystemResource("dbscript/db.sql");
    assertTrue(schema.exists(), "Run this test from the apistore directory containing dbscript/db.sql.");

    try (var connection = dataSource.getConnection()) {
      var metadata = connection.getMetaData();
      String url = metadata.getURL();
      if (!"H2".equals(metadata.getDatabaseProductName())
          || !(TEST_DATABASE_URL.equals(url) || url.startsWith(TEST_DATABASE_URL + ";"))) {
        throw new IllegalStateException("Refusing to reset a database other than " + TEST_DATABASE_URL);
      }
      try (var statement = connection.createStatement()) {
        statement.execute("DROP ALL OBJECTS");
      }
    }
    new ResourceDatabasePopulator(schema).execute(dataSource);

    customerId = customers.insert(new RequestCustomerInsert("Ana", "900000001")).id();
    productId = createProduct("Arroz", "10");
  }

  @Test
  void persistsCreditSaleAndPartialPaymentWithMatchingCashEntry() {
    String saleId = recordCreditSale();
    assertState("70.00", "3.000");
    assertRows("tcash", "operation_id", saleId, 0);

    var request = paymentRequest(newId(), "30.00");
    var payment = credits.registerPayment(request, ACTOR);

    assertEquals(request.operationId(), payment.id());
    assertEquals(customerId, payment.customerId());
    assertDecimal("30.00", payment.amount());
    assertDecimal("40.00", payment.remaining());
    assertState("40.00", "3.000");
    assertPaymentRows(request.operationId(), 1);
    assertDecimal(
        "30.00",
        jdbc.queryForObject(
            "SELECT amount FROM tcash WHERE operation_id=?", BigDecimal.class, payment.id()));

    var account = credits.getAccount(customerId);
    assertDecimal("40.00", account.customer().balance());
    assertEquals(1, account.sales().size());
    assertEquals(saleId, account.sales().getFirst().id());
    assertDecimal("70.00", account.sales().getFirst().total());
    assertEquals(1, account.details().size());
    assertEquals(productId, account.details().getFirst().productId());
    assertDecimal("7.000", account.details().getFirst().quantity());
    assertDecimal("6.0000", account.details().getFirst().cost());
    assertEquals(1, account.payments().size());
    assertEquals(payment.id(), account.payments().getFirst().id());
  }

  @Test
  void replayingCreditSaleDoesNotDuplicateDebtOrStockMovements() {
    var request = creditSaleRequest(newId());
    var original = sales.sell(request, ACTOR);
    var replay = sales.sell(request, ACTOR);

    assertEquals(original, replay);
    assertState("70.00", "3.000");
    assertSaleRows(request.operationId(), 1);
    assertRows("tcash", "operation_id", request.operationId(), 0);
    assertDecimal(
        "-7.000",
        jdbc.queryForObject(
            "SELECT quantity FROM tstock WHERE operation_id=?",
            BigDecimal.class,
            request.operationId()));
  }

  @Test
  void replayingPaymentDoesNotDuplicateBalanceChangesOrCashEntries() {
    recordCreditSale();
    var request = paymentRequest(newId(), "30.00");
    var original = credits.registerPayment(request, ACTOR);
    var replay = credits.registerPayment(request, ACTOR);

    assertEquals(original, replay);
    assertState("40.00", "3.000");
    assertPaymentRows(request.operationId(), 1);
    assertDecimal(
        "30.00",
        jdbc.queryForObject(
            "SELECT amount FROM tcash WHERE operation_id=?",
            BigDecimal.class,
            request.operationId()));
  }

  @Test
  void transferSaleAndReplayProduceOnlyOneStockAndCashMovement() {
    String operationId = newId();
    var request = new RequestSaleInsert(operationId, null, "TRANSFER",
        List.of(new RequestSaleInsert.Line(productId, decimal("2"))));

    var original = sales.sell(request, ACTOR);
    assertEquals(original, sales.sell(request, ACTOR));

    assertState("0.00", "8.000");
    assertSaleRows(operationId, 1);
    assertRows("tcash", "operation_id", operationId, 1);
    var movement = jdbc.queryForMap("SELECT method, amount, reason FROM tcash WHERE operation_id=?", operationId);
    assertEquals("TRANSFER", movement.get("method"));
    assertDecimal("20.00", (BigDecimal) movement.get("amount"));
    assertEquals("SALE", movement.get("reason"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0", "-1", "0.5"})
  void invalidUnitSaleDoesNotLeaveAStockMovementOrOperation(String quantity) {
    String operationId = newId();
    var request = new RequestSaleInsert(operationId, null, "CASH",
        List.of(new RequestSaleInsert.Line(productId, decimal(quantity))));

    assertThrows(IllegalArgumentException.class, () -> sales.sell(request, ACTOR));

    assertState("0.00", "10.000");
    assertSaleRows(operationId, 0);
    assertRows("tcash", "operation_id", operationId, 0);
  }

  @Test
  void payingTheExactBalanceSettlesTheDebtAndRejectsAnotherPayment() {
    recordCreditSale();
    var payment = paymentRequest(newId(), "70.00");
    assertDecimal("0.00", credits.registerPayment(payment, ACTOR).remaining());

    var extraPayment = paymentRequest(newId(), "0.01");
    assertThrows(IllegalArgumentException.class, () -> credits.registerPayment(extraPayment, ACTOR));
    assertState("0.00", "3.000");
    assertPaymentRows(payment.operationId(), 1);
    assertPaymentRows(extraPayment.operationId(), 0);
  }

  @Test
  void overpaymentRollsBackTheNewOperationWithoutChangingDebt() {
    recordCreditSale();
    var request = paymentRequest(newId(), "70.01");

    var failure =
        assertThrows(
            IllegalArgumentException.class, () -> credits.registerPayment(request, ACTOR));

    assertEquals("El pago supera la deuda pendiente.", failure.getMessage());
    assertState("70.00", "3.000");
    assertPaymentRows(request.operationId(), 0);
  }

  @Test
  void unavailableSecondSaleItemRollsBackTheFirstItemAndSaleHeader() {
    String unavailableProduct = createProduct("Aceite", "0");
    String operationId = newId();
    var request =
        new RequestSaleInsert(
            operationId,
            customerId,
            "CREDIT",
            List.of(
                new RequestSaleInsert.Line(productId, decimal("2")),
                new RequestSaleInsert.Line(unavailableProduct, decimal("1"))));

    var failure =
        assertThrows(IllegalArgumentException.class, () -> sales.sell(request, ACTOR));

    assertEquals("Stock insuficiente: Aceite", failure.getMessage());
    assertState("0.00", "10.000");
    assertDecimal(
        "0.000",
        jdbc.queryForObject(
            "SELECT stock FROM tproduct WHERE id=?", BigDecimal.class, unavailableProduct));
    assertSaleRows(operationId, 0);
    assertRows("tcash", "operation_id", operationId, 0);
  }

  @Test
  void cashInsertFailureRollsBackPaymentAndAllowsRetryWithTheSameId() {
    recordCreditSale();
    var request = paymentRequest(newId(), "30.00");
    jdbc.execute("ALTER TABLE tcash ADD CONSTRAINT " + CASH_CONSTRAINT + " CHECK (amount <= 20.00)");

    try {
      var failure =
          assertThrows(
              DataIntegrityViolationException.class,
              () -> credits.registerPayment(request, ACTOR));
      String cause = String.valueOf(failure.getMostSpecificCause().getMessage());
      assertTrue(cause.toLowerCase(Locale.ROOT).contains(CASH_CONSTRAINT), cause);
      assertState("70.00", "3.000");
      assertPaymentRows(request.operationId(), 0);
    } finally {
      jdbc.execute("ALTER TABLE tcash DROP CONSTRAINT " + CASH_CONSTRAINT);
    }

    var retry = credits.registerPayment(request, ACTOR);
    assertEquals(request.operationId(), retry.id());
    assertDecimal("40.00", retry.remaining());
    assertState("40.00", "3.000");
    assertPaymentRows(request.operationId(), 1);
  }

  @Test
  void rejectsOperationIdsReusedByAnotherActorOrForAnotherOperationType() {
    var request = creditSaleRequest(newId());
    sales.sell(request, ACTOR);
    var reusedPayment = paymentRequest(request.operationId(), "30.00");

    var wrongActor =
        assertThrows(
            IllegalArgumentException.class, () -> sales.sell(request, "another-cashier"));
    var wrongType =
        assertThrows(
            IllegalArgumentException.class,
            () -> credits.registerPayment(reusedPayment, ACTOR));

    assertEquals("Identificador ya utilizado.", wrongActor.getMessage());
    assertEquals("Identificador ya utilizado.", wrongType.getMessage());
    assertState("70.00", "3.000");
    assertSaleRows(request.operationId(), 1);
    assertRows("tpayment", "id", request.operationId(), 0);
    assertRows("tcash", "operation_id", request.operationId(), 0);
    assertEquals(
        "SALE",
        jdbc.queryForObject(
            "SELECT type FROM toperation WHERE id=?", String.class, request.operationId()));
  }

  @Test
  void partialPaymentAddsCashWithoutCountingTheSaleOrProfitTwice() {
    String saleId = recordCreditSale();
    var payment = credits.registerPayment(paymentRequest(newId(), "30.00"), ACTOR);
    var fixedTime = LocalDateTime.of(2026, 1, 15, 12, 0);
    jdbc.update("UPDATE tsale SET created_at=? WHERE id=?", fixedTime, saleId);
    jdbc.update("UPDATE tcash SET created_at=? WHERE operation_id=?", fixedTime, payment.id());

    var summary = inventory.summary("2026-01-15");

    assertDecimal("70.00", summary.sales().total());
    assertDecimal("28.00", summary.profit().gross());
    assertEquals(1, summary.cash().size());
    var cash = summary.cash().getFirst();
    assertEquals("CASH", cash.method());
    assertDecimal("30.00", cash.income());
    assertDecimal("0.00", cash.expense());
    assertDecimal("30.00", cash.net());
    assertEquals(1, summary.movements().size());
    var movement = summary.movements().getFirst();
    assertEquals(payment.id(), movement.operationId());
    assertEquals("CREDIT_PAYMENT", movement.reason());
    assertEquals("CASH", movement.method());
    assertDecimal("30.00", movement.amount());
    assertState("40.00", "3.000");
  }

  private String createProduct(String name, String stock) {
    return products
        .insert(
            new RequestProductInsert(
                name, "Abarrotes", "UNIT", null, decimal("10.00"), decimal("6.00"), decimal(stock)),
            ACTOR)
        .id();
  }

  private RequestSaleInsert creditSaleRequest(String operationId) {
    return new RequestSaleInsert(
        operationId,
        customerId,
        "CREDIT",
        List.of(new RequestSaleInsert.Line(productId, decimal("7"))));
  }

  private String recordCreditSale() {
    return sales.sell(creditSaleRequest(newId()), ACTOR).id();
  }

  private RequestPaymentInsert paymentRequest(String operationId, String amount) {
    return new RequestPaymentInsert(operationId, customerId, decimal(amount), "CASH");
  }

  private void assertState(String balance, String stock) {
    assertDecimal(
        balance,
        jdbc.queryForObject(
            "SELECT balance FROM tcustomer WHERE id=?", BigDecimal.class, customerId));
    assertDecimal(
        stock,
        jdbc.queryForObject("SELECT stock FROM tproduct WHERE id=?", BigDecimal.class, productId));
  }

  private void assertPaymentRows(String operationId, int expected) {
    assertRows("toperation", "id", operationId, expected);
    assertRows("tpayment", "id", operationId, expected);
    assertRows("tcash", "operation_id", operationId, expected);
  }

  private void assertSaleRows(String operationId, int expected) {
    assertRows("toperation", "id", operationId, expected);
    assertRows("tsale", "id", operationId, expected);
    assertRows("tsale_detail", "sale_id", operationId, expected);
    assertRows("tstock", "operation_id", operationId, expected);
  }

  private void assertRows(String table, String column, String value, int expected) {
    int actual =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE " + column + "=?", Integer.class, value);
    assertEquals(expected, actual, table + " rows for " + column + "=" + value);
  }

  private static void assertDecimal(String expected, BigDecimal actual) {
    assertNotNull(actual);
    assertEquals(0, decimal(expected).compareTo(actual), "Expected " + expected + " but got " + actual);
  }

  private static BigDecimal decimal(String value) {
    return new BigDecimal(value);
  }

  private static String newId() {
    return UUID.randomUUID().toString();
  }
}
