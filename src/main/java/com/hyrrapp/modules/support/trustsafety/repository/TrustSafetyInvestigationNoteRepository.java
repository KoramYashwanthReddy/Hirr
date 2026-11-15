package com.hyrrapp.modules.support.trustsafety.repository;

import com.hyrrapp.modules.support.trustsafety.entity.TrustSafetyInvestigationNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TrustSafetyInvestigationNoteRepository extends JpaRepository<TrustSafetyInvestigationNoteEntity, Long> {

    List<TrustSafetyInvestigationNoteEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    List<TrustSafetyInvestigationNoteEntity> findByInvestigationReferenceOrderByCreatedAtDesc(String investigationReference);

    long countByInvestigationId(Long investigationId);
}

