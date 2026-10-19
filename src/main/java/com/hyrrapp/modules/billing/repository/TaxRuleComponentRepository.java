package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxRuleComponentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaxRuleComponentRepository extends JpaRepository<TaxRuleComponentEntity, Long> {

    List<TaxRuleComponentEntity> findByRuleIdOrderByCalculationOrderAsc(Long ruleId);
}
