package com.hyrrapp.modules.referral.superadmin.policy.repository;

import com.hyrrapp.modules.referral.superadmin.policy.entity.GlobalReferralPolicyEntity;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyCategory;
import com.hyrrapp.modules.referral.superadmin.policy.model.GlobalPolicyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface GlobalReferralPolicyRepository extends JpaRepository<GlobalReferralPolicyEntity, Long> {

    Optional<GlobalReferralPolicyEntity> findByPolicyKey(String policyKey);

    boolean existsByPolicyKey(String policyKey);

    long countByCurrentStatus(GlobalPolicyStatus status);

    long countByCategory(GlobalPolicyCategory category);

    @Query("SELECT p FROM GlobalReferralPolicyEntity p WHERE " +
           "(:category IS NULL OR p.category = :category) AND " +
           "(:status IS NULL OR p.currentStatus = :status) AND " +
           "(CAST(:query AS string) IS NULL OR LOWER(p.name) LIKE CAST(:query AS string) OR LOWER(p.policyKey) LIKE CAST(:query AS string))")
    Page<GlobalReferralPolicyEntity> searchPolicies(
            @Param("category") GlobalPolicyCategory category,
            @Param("status") GlobalPolicyStatus status,
            @Param("query") String query,
            Pageable pageable
    );
}

