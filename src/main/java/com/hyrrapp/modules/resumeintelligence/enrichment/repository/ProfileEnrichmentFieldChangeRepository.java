package com.hyrrapp.modules.resumeintelligence.enrichment.repository;

import com.hyrrapp.modules.resumeintelligence.enrichment.entity.ProfileEnrichmentFieldChangeEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProfileEnrichmentFieldChangeRepository extends JpaRepository<ProfileEnrichmentFieldChangeEntity, Long> {

    List<ProfileEnrichmentFieldChangeEntity> findByEnrichmentIdOrderByCreatedAtAsc(Long enrichmentId);

    List<ProfileEnrichmentFieldChangeEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);
}

