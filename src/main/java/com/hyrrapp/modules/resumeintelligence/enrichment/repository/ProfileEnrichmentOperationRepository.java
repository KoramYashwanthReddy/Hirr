package com.hyrrapp.modules.resumeintelligence.enrichment.repository;

import com.hyrrapp.modules.resumeintelligence.enrichment.entity.ProfileEnrichmentOperationEntity;
import com.hyrrapp.modules.resumeintelligence.enrichment.enums.EnrichmentOperationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProfileEnrichmentOperationRepository extends JpaRepository<ProfileEnrichmentOperationEntity, Long> {

    Optional<ProfileEnrichmentOperationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ProfileEnrichmentOperationEntity> findByEnrichmentKey(String enrichmentKey);

    Optional<ProfileEnrichmentOperationEntity> findTopByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ProfileEnrichmentOperationEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ProfileEnrichmentOperationEntity> findByStagingIdOrderByCreatedAtDesc(Long stagingId);

    List<ProfileEnrichmentOperationEntity> findByCandidateIdAndStatusOrderByCreatedAtDesc(Long candidateId, EnrichmentOperationStatus status);
}

