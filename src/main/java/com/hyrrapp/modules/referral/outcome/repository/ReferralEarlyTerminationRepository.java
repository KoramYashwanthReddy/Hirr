package com.hyrrapp.modules.referral.outcome.repository;

import com.hyrrapp.modules.referral.outcome.entity.ReferralEarlyTerminationEntity;
import com.hyrrapp.modules.referral.outcome.model.OutcomeVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralEarlyTerminationRepository extends JpaRepository<ReferralEarlyTerminationEntity, Long> {

    Optional<ReferralEarlyTerminationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ReferralEarlyTerminationEntity> findByJoiningConfirmationId(Long joiningConfirmationId);

    List<ReferralEarlyTerminationEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralEarlyTerminationEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    Page<ReferralEarlyTerminationEntity> findByCompanyIdAndVerificationStatus(
            Long companyId, OutcomeVerificationStatus verificationStatus, Pageable pageable);

    Page<ReferralEarlyTerminationEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<ReferralEarlyTerminationEntity> findByVerificationStatus(
            OutcomeVerificationStatus verificationStatus, Pageable pageable);
}

