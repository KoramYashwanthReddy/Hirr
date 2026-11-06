package com.hyrrapp.modules.resumeintelligence.enrichment.repository;

import com.hyrrapp.modules.resumeintelligence.enrichment.entity.ProfileEnrichmentAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProfileEnrichmentAuditEventRepository extends JpaRepository<ProfileEnrichmentAuditEventEntity, Long> {

    List<ProfileEnrichmentAuditEventEntity> findByEnrichmentIdOrderByCreatedAtDesc(Long enrichmentId);

    List<ProfileEnrichmentAuditEventEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);
}

