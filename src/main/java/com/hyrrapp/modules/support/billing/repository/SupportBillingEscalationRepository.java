package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingEscalationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBillingEscalationRepository extends JpaRepository<SupportBillingEscalationEntity, Long> {

    Optional<SupportBillingEscalationEntity> findByEscalationReference(String escalationReference);

    List<SupportBillingEscalationEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    List<SupportBillingEscalationEntity> findByTargetTeam(String targetTeam);

    List<SupportBillingEscalationEntity> findByEscalationStatus(String escalationStatus);

    long countByEscalationStatus(String escalationStatus);
}

