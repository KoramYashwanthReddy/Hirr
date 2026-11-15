package com.hyrrapp.modules.support.improvement.repository;

import com.hyrrapp.modules.support.improvement.entity.EvidenceReferenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EvidenceReferenceRepository extends JpaRepository<EvidenceReferenceEntity, Long> {

    Optional<EvidenceReferenceEntity> findByEvidenceId(String evidenceId);

    List<EvidenceReferenceEntity> findByPlan_PlanIdOrderByCreatedAtAsc(String planId);
}

