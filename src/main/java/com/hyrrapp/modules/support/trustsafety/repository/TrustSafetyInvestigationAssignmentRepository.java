package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationAssignmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyInvestigationAssignmentRepository extends JpaRepository<TrustSafetyInvestigationAssignmentEntity, Long> {

    List<TrustSafetyInvestigationAssignmentEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    List<TrustSafetyInvestigationAssignmentEntity> findByInvestigationReferenceOrderByCreatedAtDesc(String investigationReference);

    List<TrustSafetyInvestigationAssignmentEntity> findByNewInvestigatorId(String newInvestigatorId);
}

