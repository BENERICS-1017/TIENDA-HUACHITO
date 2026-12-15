package com.epiis.apistore.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.epiis.apistore.entity.EntityProduct;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;

@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
class ProductSearchRepositoryTest {
  @Autowired private RepositoryProduct products;

  @Test
  void combinesCaseInsensitiveTextCategoryPriceAndStockPredicates() {
    products.save(product("p1", "Arroz integral", "Abarrotes", "4.50", "8"));
    products.save(product("p2", "Arroz premium", "Abarrotes", "7.00", "8"));
    products.save(product("p3", "Arroz agotado", "Abarrotes", "4.00", "0"));
    products.save(product("p4", "Leche", "Lácteos", "4.00", "8"));

    var result =
        products.search(
            new ProductSearchFilter(
                "  ARROZ  ",
                "abarrotes",
                new BigDecimal("3.00"),
                new BigDecimal("5.00"),
                true),
            PageRequest.of(0, 20));

    assertEquals(1, result.getTotalElements());
    assertEquals("p1", result.getContent().getFirst().id);
  }

  @Test
  void filtersOutOfStockProductsAndReturnsPaginationMetadata() {
    products.save(product("p1", "Arroz", "Abarrotes", "4.50", "0"));
    products.save(product("p2", "Azúcar", "Abarrotes", "3.50", "0"));
    products.save(product("p3", "Leche", "Lácteos", "4.00", "5"));

    var result =
        products.search(
            new ProductSearchFilter(null, null, null, null, false), PageRequest.of(0, 1));

    assertEquals(2, result.getTotalElements());
    assertEquals(2, result.getTotalPages());
    assertEquals(1, result.getContent().size());
  }

  @Test
  void treatsLikeWildcardsInTheSearchTextAsLiteralCharacters() {
    products.save(product("p1", "100% natural", "Abarrotes", "4.50", "8"));
    products.save(product("p2", "100X natural", "Abarrotes", "4.50", "8"));

    var result =
        products.search(
            new ProductSearchFilter("%", null, null, null, null), PageRequest.of(0, 20));

    assertEquals(1, result.getTotalElements());
    assertEquals("p1", result.getContent().getFirst().id);
  }

  private static EntityProduct product(
      String id, String name, String category, String price, String stock) {
    var product = new EntityProduct();
    product.id = id;
    product.name = name;
    product.category = category;
    product.unit = "UNIT";
    product.price = new BigDecimal(price);
    product.cost = BigDecimal.ONE;
    product.stock = new BigDecimal(stock);
    product.active = true;
    return product;
  }
}
