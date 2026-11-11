package com.hyrrapp.modules.referral.privacy.repository;

import com.hyrrapp.modules.referral.privacy.entity.ReferralRetentionPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralRetentionPolicyRepository extends JpaRepository<ReferralRetentionPolicyEntity, Long> {

    Optional<ReferralRetentionPolicyEntity> findByPolicyCode(String policyCode);

    List<ReferralRetentionPolicyEntity> findByEnabledTrue();

    Optional<ReferralRetentionPolicyEntity> findByCategoryNameAndEnabledTrue(String categoryName);
}

