package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralBountyEvaluationEntity;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralBountyEvaluationRepository extends JpaRepository<ReferralBountyEvaluationEntity, Long> {

    List<ReferralBountyEvaluationEntity> findByCompanyIdAndReferralIdOrderByEvaluatedAtDesc(
            Long companyId, Long referralId);

    Page<ReferralBountyEvaluationEntity> findByCompanyIdAndCampaignIdOrderByEvaluatedAtDesc(
            Long companyId, Long campaignId, Pageable pageable);

    Optional<ReferralBountyEvaluationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralBountyEvaluationEntity> findByIdempotencyKeyAndCompanyId(String idempotencyKey, Long companyId);

    Optional<ReferralBountyEvaluationEntity> findFirstByReferralIdAndEvaluatedMilestoneOrderByEvaluatedAtDesc(
            Long referralId, RewardMilestone evaluatedMilestone);
}
