package com.hyrrapp.modules.referral.superadmin.policy.repository;

import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyVersionEntity;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface GlobalReferralPolicyVersionRepository extends JpaRepository<GlobalReferralPolicyVersionEntity, Long> {

    List<GlobalReferralPolicyVersionEntity> findByPolicyIdOrderByVersionNumberDesc(Long policyId);

    List<GlobalReferralPolicyVersionEntity> findByPolicyKeyOrderByVersionNumberDesc(String policyKey);

    Optional<GlobalReferralPolicyVersionEntity> findByPolicyKeyAndVersionNumber(String policyKey, Integer versionNumber);

    Optional<GlobalReferralPolicyVersionEntity> findFirstByPolicyKeyAndStatusOrderByVersionNumberDesc(
            String policyKey, GlobalPolicyStatus status);

    @Query("SELECT v FROM GlobalReferralPolicyVersionEntity v WHERE " +
           "v.policyKey = :policyKey AND v.status = 'ACTIVE' AND " +
           "(v.effectiveFrom IS NULL OR v.effectiveFrom <= :asOf) AND " +
           "(v.effectiveUntil IS NULL OR v.effectiveUntil >= :asOf) " +
           "ORDER BY v.versionNumber DESC")
    List<GlobalReferralPolicyVersionEntity> findEffectiveVersions(
            @Param("policyKey") String policyKey,
            @Param("asOf") LocalDateTime asOf
    );

    @Query("SELECT v FROM GlobalReferralPolicyVersionEntity v WHERE " +
           "v.policyKey = :policyKey AND (:versionId IS NULL OR v.id != :versionId) AND " +
           "v.status IN ('ACTIVE', 'SCHEDULED') AND " +
           "((:from <= v.effectiveUntil OR v.effectiveUntil IS NULL) AND (:until >= v.effectiveFrom OR :until IS NULL))")
    List<GlobalReferralPolicyVersionEntity> findOverlappingEffectiveVersions(
            @Param("policyKey") String policyKey,
            @Param("versionId") Long versionId,
            @Param("from") LocalDateTime from,
            @Param("until") LocalDateTime until
    );

    @Query("SELECT v FROM GlobalReferralPolicyVersionEntity v WHERE " +
           "v.status = 'SCHEDULED' AND v.effectiveFrom <= :now")
    List<GlobalReferralPolicyVersionEntity> findScheduledDueForActivation(@Param("now") LocalDateTime now);
}

