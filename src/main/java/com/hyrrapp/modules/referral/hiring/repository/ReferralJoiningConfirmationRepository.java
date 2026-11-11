package com.hyrrapp.modules.referral.hiring.repository;

import com.hyrrapp.modules.referral.hiring.entity.ReferralJoiningConfirmationEntity;
import com.hyrrapp.modules.referral.hiring.model.JoiningConfirmationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralJoiningConfirmationRepository extends JpaRepository<ReferralJoiningConfirmationEntity, Long> {

    Optional<ReferralJoiningConfirmationEntity> findByJobApplicationIdAndHiringVerificationId(
            Long jobApplicationId, Long hiringVerificationId);

    Optional<ReferralJoiningConfirmationEntity> findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
            Long jobApplicationId, JoiningConfirmationStatus status);

    List<ReferralJoiningConfirmationEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralJoiningConfirmationEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    Optional<ReferralJoiningConfirmationEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralJoiningConfirmationEntity> findByCompanyIdAndStatus(
            Long companyId, JoiningConfirmationStatus status, Pageable pageable);

    Page<ReferralJoiningConfirmationEntity> findByStatus(
            JoiningConfirmationStatus status, Pageable pageable);
}

