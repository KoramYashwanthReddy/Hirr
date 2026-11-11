package com.hyrrapp.modules.fraudqueue.repository;

import com.hyrrapp.modules.fraudqueue.entity.FraudEnforcementActionEntity;
import com.hyrrapp.modules.fraudqueue.model.EnforcementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FraudEnforcementActionRepository extends JpaRepository<FraudEnforcementActionEntity, Long> {

    Optional<FraudEnforcementActionEntity> findByActionReference(String actionReference);

    Optional<FraudEnforcementActionEntity> findByCompanyIdAndActionReference(Long companyId, String actionReference);

    List<FraudEnforcementActionEntity> findByInvestigationCaseId(Long caseId);

    Page<FraudEnforcementActionEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<FraudEnforcementActionEntity> findByCompanyIdAndStatus(Long companyId, EnforcementStatus status, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndStatus(Long companyId, EnforcementStatus status);

    long countByStatus(EnforcementStatus status);
}

