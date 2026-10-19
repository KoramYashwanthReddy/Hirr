package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.TaxRuleEntity;
import com.hyrrapp.modules.billing.entity.TaxRuleStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TaxRuleRepository extends JpaRepository<TaxRuleEntity, Long> {

    Optional<TaxRuleEntity> findByRuleIdentifier(String ruleIdentifier);

    List<TaxRuleEntity> findByJurisdictionCode(String jurisdictionCode);

    List<TaxRuleEntity> findByJurisdictionCodeAndCategoryCode(String jurisdictionCode, String categoryCode);

    List<TaxRuleEntity> findByStatus(TaxRuleStatus status);

    @Query("SELECT r FROM TaxRuleEntity r WHERE r.jurisdictionCode = :jurisdictionCode " +
           "AND r.categoryCode = :categoryCode " +
           "AND r.status = :status " +
           "AND r.effectiveFrom <= :targetDate " +
           "AND (r.effectiveTo IS NULL OR r.effectiveTo >= :targetDate) " +
           "ORDER BY r.priority DESC, r.version DESC")
    List<TaxRuleEntity> findEffectiveRules(
            @Param("jurisdictionCode") String jurisdictionCode,
            @Param("categoryCode") String categoryCode,
            @Param("status") TaxRuleStatus status,
            @Param("targetDate") LocalDateTime targetDate
    );
}
