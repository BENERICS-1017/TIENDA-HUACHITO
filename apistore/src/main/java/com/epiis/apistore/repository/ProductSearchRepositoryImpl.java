package com.epiis.apistore.repository;

import com.epiis.apistore.entity.EntityProduct;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;

@Repository
public class ProductSearchRepositoryImpl implements ProductSearchRepository {
  @PersistenceContext private EntityManager entityManager;

  @Override
  public Page<EntityProduct> search(ProductSearchFilter filter, Pageable pageable) {
    CriteriaBuilder builder = entityManager.getCriteriaBuilder();
    CriteriaQuery<EntityProduct> query = builder.createQuery(EntityProduct.class);
    Root<EntityProduct> product = query.from(EntityProduct.class);
    query
        .select(product)
        .where(predicates(builder, product, filter).toArray(Predicate[]::new))
        .orderBy(builder.asc(builder.lower(product.<String>get("name"))), builder.asc(product.get("id")));

    TypedQuery<EntityProduct> results = entityManager.createQuery(query);
    results.setFirstResult(Math.toIntExact(pageable.getOffset()));
    results.setMaxResults(pageable.getPageSize());

    CriteriaQuery<Long> countQuery = builder.createQuery(Long.class);
    Root<EntityProduct> countRoot = countQuery.from(EntityProduct.class);
    countQuery
        .select(builder.count(countRoot))
        .where(predicates(builder, countRoot, filter).toArray(Predicate[]::new));
    long total = entityManager.createQuery(countQuery).getSingleResult();

    return new PageImpl<>(results.getResultList(), pageable, total);
  }

  private List<Predicate> predicates(
      CriteriaBuilder builder, Root<EntityProduct> product, ProductSearchFilter filter) {
    List<Predicate> predicates = new ArrayList<>();
    predicates.add(builder.isTrue(product.get("active")));

    String text = normalized(filter.text());
    if (text != null) {
      String pattern = "%" + escapeLike(text) + "%";
      predicates.add(
          builder.or(
              builder.like(builder.lower(product.<String>get("name")), pattern, '\\'),
              builder.like(builder.lower(product.<String>get("barcode")), pattern, '\\')));
    }

    String category = normalized(filter.category());
    if (category != null) {
      predicates.add(
          builder.equal(
              builder.lower(product.<String>get("category")), category.toLowerCase(Locale.ROOT)));
    }
    if (filter.minPrice() != null) {
      predicates.add(
          builder.greaterThanOrEqualTo(
              product.<BigDecimal>get("price"), filter.minPrice()));
    }
    if (filter.maxPrice() != null) {
      predicates.add(
          builder.lessThanOrEqualTo(
              product.<BigDecimal>get("price"), filter.maxPrice()));
    }
    if (filter.inStock() != null) {
      if (filter.inStock()) {
        predicates.add(
            builder.greaterThan(product.<BigDecimal>get("stock"), BigDecimal.ZERO));
      } else {
        predicates.add(
            builder.lessThanOrEqualTo(product.<BigDecimal>get("stock"), BigDecimal.ZERO));
      }
    }
    return predicates;
  }

  private static String normalized(String value) {
    if (value == null || value.isBlank()) return null;
    return value.trim().toLowerCase(Locale.ROOT);
  }

  private static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
