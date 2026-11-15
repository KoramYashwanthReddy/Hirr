package com.hyrrapp.modules.support.trustsafety.evidence.repository;

import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyAccessGrantEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TrustSafetyAccessGrantRepository extends JpaRepository<TrustSafetyAccessGrantEntity, Long> {

    Optional<TrustSafetyAccessGrantEntity> findByGrantReference(String grantReference);

    List<TrustSafetyAccessGrantEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyAccessGrantEntity> findByGrantedToUserIdAndIsRevokedFalse(Long grantedToUserId);

    List<TrustSafetyAccessGrantEntity> findByInvestigationIdAndGrantedToUserIdAndIsRevokedFalse(Long investigationId, Long grantedToUserId);

    List<TrustSafetyAccessGrantEntity> findByEvidenceIdAndGrantedToUserIdAndIsRevokedFalse(Long evidenceId, Long grantedToUserId);

    long countByIsRevokedFalseAndExpiresAtAfter(LocalDateTime now);
}

