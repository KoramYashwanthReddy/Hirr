package com.hyrrapp.modules.support.trustsafety.evidence.repository;

import com.hyrrapp.modules.support.trustsafety.evidence.entity.TrustSafetyEnforcementActionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TrustSafetyEnforcementActionRepository extends JpaRepository<TrustSafetyEnforcementActionEntity, Long> {

    Optional<TrustSafetyEnforcementActionEntity> findByEnforcementReference(String enforcementReference);

    Optional<TrustSafetyEnforcementActionEntity> findByIdempotencyKey(String idempotencyKey);

    List<TrustSafetyEnforcementActionEntity> findByInvestigationId(Long investigationId);

    List<TrustSafetyEnforcementActionEntity> findByStatus(String status);

    List<TrustSafetyEnforcementActionEntity> findByTargetTypeAndTargetId(String targetType, Long targetId);

    Page<TrustSafetyEnforcementActionEntity> findByStatus(String status, Pageable pageable);

    long countByStatus(String status);
}

