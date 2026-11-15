package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyAuditEventRepository extends JpaRepository<TrustSafetyAuditEventEntity, Long> {

    List<TrustSafetyAuditEventEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    List<TrustSafetyAuditEventEntity> findByInvestigationReferenceOrderByCreatedAtDesc(String investigationReference);

    Page<TrustSafetyAuditEventEntity> findByInvestigationId(Long investigationId, Pageable pageable);

    List<TrustSafetyAuditEventEntity> findByActorIdOrderByCreatedAtDesc(String actorId);
}

