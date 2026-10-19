package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.FeatureFlagTargetingRule;
import com.hyrrapp.modules.featureflag.entity.TargetingEffect;
import com.hyrrapp.modules.featureflag.entity.TargetingRuleStatus;
import com.hyrrapp.modules.featureflag.entity.TargetingSubjectType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FeatureFlagTargetingRuleRepository extends JpaRepository<FeatureFlagTargetingRule, Long> {

    List<FeatureFlagTargetingRule> findByFeatureFlagIdAndEnvironmentIdAndStatusOrderByPriorityAsc(
            Long featureFlagId, Long environmentId, TargetingRuleStatus status
    );

    List<FeatureFlagTargetingRule> findByFeatureFlagFlagKeyAndEnvironmentKeyAndStatusOrderByPriorityAsc(
            String flagKey, String envKey, TargetingRuleStatus status
    );

    @Query("SELECT r FROM FeatureFlagTargetingRule r WHERE r.featureFlag.id = :featureFlagId AND r.environment.id = :environmentId AND " +
            "(:status IS NULL OR r.status = :status) AND " +
            "(:effect IS NULL OR r.effect = :effect) AND " +
            "(:subjectType IS NULL OR r.subjectType = :subjectType) AND " +
            "(CAST(:search AS string) IS NULL OR LOWER(r.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(r.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(r.subjectReference) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<FeatureFlagTargetingRule> searchRules(
            @Param("featureFlagId") Long featureFlagId,
            @Param("environmentId") Long environmentId,
            @Param("status") TargetingRuleStatus status,
            @Param("effect") TargetingEffect effect,
            @Param("subjectType") TargetingSubjectType subjectType,
            @Param("search") String search,
            Pageable pageable
    );

    long countByFeatureFlagIdAndEnvironmentId(Long featureFlagId, Long environmentId);

    long countByFeatureFlagIdAndEnvironmentIdAndStatus(Long featureFlagId, Long environmentId, TargetingRuleStatus status);
}
