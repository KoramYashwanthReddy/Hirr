package com.hyrrapp.modules.support.selfservice.portal.repository;

import com.hyrrapp.modules.support.selfservice.portal.entity.SelfServiceEscalationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SelfServiceEscalationRepository extends JpaRepository<SelfServiceEscalationEntity, Long> {
    Optional<SelfServiceEscalationEntity> findByEscalationId(String escalationId);
    Optional<SelfServiceEscalationEntity> findByIdempotencyKey(String idempotencyKey);
    Optional<SelfServiceEscalationEntity> findByTroubleshootingSessionIdAndUserId(String troubleshootingSessionId, Long userId);
    List<SelfServiceEscalationEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
    List<SelfServiceEscalationEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

