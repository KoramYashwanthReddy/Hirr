package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaxCategoryRepository extends JpaRepository<TaxCategoryEntity, Long> {

    Optional<TaxCategoryEntity> findByCode(String code);

    List<TaxCategoryEntity> findByIsTaxable(Boolean isTaxable);
}
