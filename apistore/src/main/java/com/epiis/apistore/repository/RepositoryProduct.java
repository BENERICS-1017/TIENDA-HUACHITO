package com.epiis.apistore.repository;

import com.epiis.apistore.entity.EntityProduct;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositoryProduct
    extends JpaRepository<EntityProduct, String>, ProductSearchRepository {
  List<EntityProduct> findByActiveTrueOrderByNameAsc();
}
