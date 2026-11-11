package com.hyrrapp.modules.referral.interviewreward.repository;

import com.hyrrapp.modules.referral.interviewreward.entity.ReferralInterviewRewardEligibilityEntity;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardEligibilityStatus;
import com.hyrrapp.modules.referral.interviewreward.model.InterviewRewardMilestone;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralInterviewRewardEligibilityRepository extends JpaRepository<ReferralInterviewRewardEligibilityEntity, Long> {

    List<ReferralInterviewRewardEligibilityEntity> findByReferralSubmissionId(Long referralSubmissionId);

    List<ReferralInterviewRewardEligibilityEntity> findByJobApplicationId(Long jobApplicationId);

    List<ReferralInterviewRewardEligibilityEntity> findByInterviewId(Long interviewId);

    Optional<ReferralInterviewRewardEligibilityEntity> findByReferralSubmissionIdAndInterviewIdAndQualifyingMilestone(
            Long referralSubmissionId, Long interviewId, InterviewRewardMilestone milestone);

    Page<ReferralInterviewRewardEligibilityEntity> findByCompanyIdAndStatus(
            Long companyId, InterviewRewardEligibilityStatus status, Pageable pageable);

    Page<ReferralInterviewRewardEligibilityEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralInterviewRewardEligibilityEntity> findByStatus(InterviewRewardEligibilityStatus status, Pageable pageable);

    long countByReferralSubmissionIdAndStatus(Long referralSubmissionId, InterviewRewardEligibilityStatus status);

    Optional<ReferralInterviewRewardEligibilityEntity> findByIdempotencyKey(String idempotencyKey);
}

