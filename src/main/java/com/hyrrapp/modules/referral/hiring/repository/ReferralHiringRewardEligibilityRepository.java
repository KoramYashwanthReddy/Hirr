package com.hyrrapp.modules.referral.hiring.repository;

import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralHiringRewardEligibilityRepository extends JpaRepository<ReferralHiringRewardEligibilityEntity, Long> {

    Optional<ReferralHiringRewardEligibilityEntity> findByReferralSubmissionIdAndJobApplicationIdAndQualifyingMilestone(
            Long referralSubmissionId, Long jobApplicationId, HiringRewardMilestone qualifyingMilestone);

    List<ReferralHiringRewardEligibilityEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralHiringRewardEligibilityEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    Optional<ReferralHiringRewardEligibilityEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralHiringRewardEligibilityEntity> findByCompanyIdAndStatus(
            Long companyId, HiringRewardEligibilityStatus status, Pageable pageable);

    Page<ReferralHiringRewardEligibilityEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralHiringRewardEligibilityEntity> findByStatus(
            HiringRewardEligibilityStatus status, Pageable pageable);
}

