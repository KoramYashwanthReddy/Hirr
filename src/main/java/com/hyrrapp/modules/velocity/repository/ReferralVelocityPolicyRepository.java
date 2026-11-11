package com.hyrrapp.modules.velocity.repository;

import com.hyrrapp.modules.velocity.entity.ReferralVelocityPolicyEntity;
import com.hyrrapp.modules.velocity.model.VelocityActivityType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralVelocityPolicyRepository extends JpaRepository<ReferralVelocityPolicyEntity, Long> {

    Optional<ReferralVelocityPolicyEntity> findByPolicyCode(String policyCode);

    List<ReferralVelocityPolicyEntity> findByActivityTypeAndActiveTrue(VelocityActivityType activityType);

    @Query("SELECT p FROM ReferralVelocityPolicyEntity p WHERE p.activityType = :activityType AND p.active = true AND (p.companyId IS NULL OR p.companyId = :companyId)")
    List<ReferralVelocityPolicyEntity> findActivePoliciesForActivityAndCompany(
            @Param("activityType") VelocityActivityType activityType,
            @Param("companyId") Long companyId
    );

    Page<ReferralVelocityPolicyEntity> findByCompanyId(Long companyId, Pageable pageable);

    @Query("SELECT p FROM ReferralVelocityPolicyEntity p WHERE (:companyId IS NULL OR p.companyId IS NULL OR p.companyId = :companyId) AND (:activityType IS NULL OR p.activityType = :activityType)")
    Page<ReferralVelocityPolicyEntity> searchPolicies(
            @Param("companyId") Long companyId,
            @Param("activityType") VelocityActivityType activityType,
            Pageable pageable
    );
}

