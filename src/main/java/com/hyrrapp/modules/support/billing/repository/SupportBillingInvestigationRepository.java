package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingInvestigationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportBillingInvestigationRepository extends JpaRepository<SupportBillingInvestigationEntity, Long> {

    Optional<SupportBillingInvestigationEntity> findByInvestigationReference(String investigationReference);

    List<SupportBillingInvestigationEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    List<SupportBillingInvestigationEntity> findByInvestigationType(String investigationType);

    long countByCaseId(Long caseId);
}

