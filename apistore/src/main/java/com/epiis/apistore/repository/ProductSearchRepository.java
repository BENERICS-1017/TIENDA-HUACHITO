package com.epiis.apistore.repository;

import com.epiis.apistore.entity.EntityProduct;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ProductSearchRepository {
  Page<EntityProduct> search(ProductSearchFilter filter, Pageable pageable);
}
