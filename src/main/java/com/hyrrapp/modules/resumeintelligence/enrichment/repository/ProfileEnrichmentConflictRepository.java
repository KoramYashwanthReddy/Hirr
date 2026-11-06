package com.hyrrapp.modules.resumeintelligence.enrichment.repository;

import com.hyrrapp.modules.resumeintelligence.enrichment.entity.ProfileEnrichmentConflictEntity;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentConflictStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProfileEnrichmentConflictRepository extends JpaRepository<ProfileEnrichmentConflictEntity, Long> {

    List<ProfileEnrichmentConflictEntity> findByEnrichmentIdOrderByCreatedAtAsc(Long enrichmentId);

    List<ProfileEnrichmentConflictEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ProfileEnrichmentConflictEntity> findByCandidateIdAndStatusOrderByCreatedAtDesc(Long candidateId, EnrichmentConflictStatus status);

    long countByCandidateIdAndStatus(Long candidateId, EnrichmentConflictStatus status);
}

