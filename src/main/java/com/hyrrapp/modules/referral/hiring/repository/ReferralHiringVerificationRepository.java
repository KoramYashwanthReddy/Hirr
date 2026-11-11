package com.hyrrapp.modules.referral.hiring.repository;

import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringVerificationEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringVerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReferralHiringVerificationRepository extends JpaRepository<ReferralHiringVerificationEntity, Long> {

    Optional<ReferralHiringVerificationEntity> findByJobApplicationIdAndOfferIdAndOfferVersion(
            Long jobApplicationId, Long offerId, Integer offerVersion);

    Optional<ReferralHiringVerificationEntity> findFirstByJobApplicationIdAndStatusOrderByCreatedAtDesc(
            Long jobApplicationId, HiringVerificationStatus status);

    List<ReferralHiringVerificationEntity> findByJobApplicationIdOrderByCreatedAtDesc(Long jobApplicationId);

    List<ReferralHiringVerificationEntity> findByReferralSubmissionIdOrderByCreatedAtDesc(Long referralSubmissionId);

    Optional<ReferralHiringVerificationEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralHiringVerificationEntity> findByCompanyIdAndStatus(
            Long companyId, HiringVerificationStatus status, Pageable pageable);

    Page<ReferralHiringVerificationEntity> findByStatus(
            HiringVerificationStatus status, Pageable pageable);
}

