package com.hyrrapp.modules.referral.repository;

import com.hyrrapp.modules.referral.entity.ReferralBountyRuleEntity;
import com.hyrrapp.modules.referral.model.BountyRuleStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralBountyRuleRepository extends JpaRepository<ReferralBountyRuleEntity, Long> {

    List<ReferralBountyRuleEntity> findByCompanyIdAndCampaignIdOrderByRulePriorityDescCreatedAtDesc(
            Long companyId, Long campaignId);

    List<ReferralBountyRuleEntity> findByCompanyIdAndCampaignIdAndStatusOrderByRulePriorityDescCreatedAtDesc(
            Long companyId, Long campaignId, BountyRuleStatus status);

    Page<ReferralBountyRuleEntity> findByCompanyIdAndCampaignId(
            Long companyId, Long campaignId, Pageable pageable);

    Optional<ReferralBountyRuleEntity> findByIdAndCompanyId(Long id, Long companyId);

    long countByCampaignIdAndCompanyIdAndStatus(Long campaignId, Long companyId, BountyRuleStatus status);

    @Query("SELECT r FROM ReferralBountyRuleEntity r " +
           "WHERE r.companyId = :companyId " +
           "  AND r.campaignId = :campaignId " +
           "  AND r.status = 'ACTIVE' " +
           "  AND r.targetMilestone = :milestone " +
           "  AND (:jobId IS NULL OR r.jobId = :jobId OR r.jobId IS NULL) " +
           "ORDER BY CASE WHEN r.jobId = :jobId THEN 1 ELSE 0 END DESC, r.rulePriority DESC, r.createdAt DESC")
    List<ReferralBountyRuleEntity> findCandidateRulesForEvaluation(
            @Param("companyId") Long companyId,
            @Param("campaignId") Long campaignId,
            @Param("jobId") Long jobId,
            @Param("milestone") RewardMilestone milestone);

    @Query("SELECT r FROM ReferralBountyRuleEntity r " +
           "WHERE r.companyId = :companyId " +
           "  AND r.campaignId = :campaignId " +
           "  AND r.status = 'ACTIVE' " +
           "  AND r.targetMilestone = :milestone " +
           "  AND ((:jobId IS NULL AND r.jobId IS NULL) OR (:jobId IS NOT NULL AND r.jobId = :jobId)) " +
           "  AND (:excludeRuleId IS NULL OR r.id != :excludeRuleId)")
    List<ReferralBountyRuleEntity> findConflictingActiveRules(
            @Param("companyId") Long companyId,
            @Param("campaignId") Long campaignId,
            @Param("jobId") Long jobId,
            @Param("milestone") RewardMilestone milestone,
            @Param("excludeRuleId") Long excludeRuleId);
}

