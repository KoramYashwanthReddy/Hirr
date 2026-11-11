package com.hyrrapp.modules.anomaly.repository;

import com.hyrrapp.modules.anomaly.entity.ReferralAnomalyRuleEntity;
import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralAnomalyRuleRepository extends JpaRepository<ReferralAnomalyRuleEntity, Long> {

    Optional<ReferralAnomalyRuleEntity> findByRuleCode(String ruleCode);

    List<ReferralAnomalyRuleEntity> findByEnabledTrue();

    @Query("SELECT r FROM ReferralAnomalyRuleEntity r WHERE r.enabled = true AND (r.applicableActivity = 'ALL' OR r.applicableActivity = :activityType)")
    List<ReferralAnomalyRuleEntity> findActiveRulesForActivity(@Param("activityType") String activityType);

    @Query("SELECT r FROM ReferralAnomalyRuleEntity r WHERE (:category IS NULL OR r.anomalyCategory = :category) " +
           "AND (:enabled IS NULL OR r.enabled = :enabled)")
    Page<ReferralAnomalyRuleEntity> searchRules(
            @Param("category") AnomalyCategory category,
            @Param("enabled") Boolean enabled,
            Pageable pageable
    );
}

