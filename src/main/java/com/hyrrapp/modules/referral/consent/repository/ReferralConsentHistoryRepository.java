package com.hyrrapp.modules.referral.consent.repository;

import com.hyrrapp.modules.referral.consent.entity.ReferralConsentHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralConsentHistoryRepository extends JpaRepository<ReferralConsentHistoryEntity, Long> {

    List<ReferralConsentHistoryEntity> findByConsentIdOrderByCreatedAtDesc(Long consentId);

    List<ReferralConsentHistoryEntity> findByCandidateUserIdOrderByCreatedAtDesc(Long candidateUserId);
}

