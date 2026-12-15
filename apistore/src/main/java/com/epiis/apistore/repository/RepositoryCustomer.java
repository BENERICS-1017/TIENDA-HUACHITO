package com.epiis.apistore.repository;

import com.epiis.apistore.entity.EntityCustomer;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepositoryCustomer extends JpaRepository<EntityCustomer, String> {
  List<EntityCustomer> findByActiveTrueOrderByNameAsc();
}
