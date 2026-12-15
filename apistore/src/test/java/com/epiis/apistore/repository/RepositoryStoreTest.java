package com.epiis.apistore.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class RepositoryStoreTest {
  private JdbcTemplate jdbc;
  private RepositoryStore store;

  @BeforeEach
  void setUp() {
    jdbc = mock(JdbcTemplate.class);
    store = new RepositoryStore(jdbc);
  }

  @Test
  void locksTheStoreBeforeWrites() {
    store.lock();
    verify(jdbc).queryForObject("SELECT id FROM tlock WHERE id=1 FOR UPDATE", Integer.class);
  }

  @Test
  void loadsAnActiveProductThroughARepositoryOperation() {
    var row = Map.<String, Object>of("value", "found");
    when(jdbc.queryForList(
            eq("SELECT * FROM tproduct WHERE id=? AND active=1"), any(Object[].class)))
        .thenReturn(List.of(row));

    assertEquals(row, store.activeProduct("p1"));
    verify(jdbc)
        .queryForList(
            "SELECT * FROM tproduct WHERE id=? AND active=1", new Object[] {"p1"});
  }

  @Test
  void requiresExactlyOneRowForSingleResultQueries() {
    when(jdbc.queryForList(
            eq("SELECT * FROM tproduct WHERE id=? AND active=1"), any(Object[].class)))
        .thenReturn(List.of(), List.of(Map.of("value", "a"), Map.of("value", "b")));

    assertThrows(IllegalArgumentException.class, () -> store.activeProduct("missing"));
    assertThrows(IllegalArgumentException.class, () -> store.activeProduct("duplicate"));
  }

  @Test
  void loadsProductImageAndUnitWithCustomerCreditDetails() {
    String query =
        "SELECT d.*,p.name,p.unit,p.image_path FROM tsale_detail d JOIN tsale s ON s.id=d.sale_id JOIN tproduct p ON p.id=d.product_id WHERE s.customer_id=? ORDER BY s.created_at DESC";
    when(jdbc.queryForList(eq(query), any(Object[].class))).thenReturn(List.of());

    assertEquals(List.of(), store.saleDetailsForCustomer("c1"));
    verify(jdbc).queryForList(query, new Object[] {"c1"});
  }

  @Test
  void queriesTopProductsWithinTheRequestedPeriod() {
    var start = LocalDateTime.parse("2026-11-01T00:00:00");
    var end = LocalDateTime.parse("2026-12-01T00:00:00");
    when(jdbc.queryForList(
            eq(
                "SELECT p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path,SUM(d.quantity) quantity_sold "
                    + "FROM tsale s JOIN tsale_detail d ON d.sale_id=s.id JOIN tproduct p ON p.id=d.product_id "
                    + "WHERE s.created_at>=? AND s.created_at<? AND p.active=1 AND p.stock>0 "
                    + "GROUP BY p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path "
                    + "ORDER BY quantity_sold DESC,COUNT(DISTINCT s.id) DESC,p.name ASC LIMIT 10"),
            any(Object[].class)))
        .thenReturn(List.of());

    assertEquals(List.of(), store.topProducts(start, end));
    verify(jdbc)
        .queryForList(
            "SELECT p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path,SUM(d.quantity) quantity_sold "
                + "FROM tsale s JOIN tsale_detail d ON d.sale_id=s.id JOIN tproduct p ON p.id=d.product_id "
                + "WHERE s.created_at>=? AND s.created_at<? AND p.active=1 AND p.stock>0 "
                + "GROUP BY p.id,p.name,p.category,p.unit,p.price,p.stock,p.image_path "
                + "ORDER BY quantity_sold DESC,COUNT(DISTINCT s.id) DESC,p.name ASC LIMIT 10",
            new Object[] {start, end});
  }
}
