package com.hyrrapp.modules.referral.privacy.repository;

import com.hyrrapp.modules.referral.privacy.entity.ReferralPrivacyRequestEntity;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ReferralPrivacyRequestRepository extends JpaRepository<ReferralPrivacyRequestEntity, Long> {

    Optional<ReferralPrivacyRequestEntity> findByRequestRef(String requestRef);

    Optional<ReferralPrivacyRequestEntity> findByIdempotencyKey(String idempotencyKey);

    Page<ReferralPrivacyRequestEntity> findByCandidateUserId(Long candidateUserId, Pageable pageable);

    Page<ReferralPrivacyRequestEntity> findByStatus(ReferralPrivacyRequestStatus status, Pageable pageable);
}

