package com.hyrrapp.modules.support.trustsafety.recruitment.repository;

import com.hyrrapp.modules.support.trustsafety.recruitment.entity.RelatedInvestigationLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RelatedInvestigationLinkRepository extends JpaRepository<RelatedInvestigationLinkEntity, Long> {

    List<RelatedInvestigationLinkEntity> findBySourceInvestigationId(Long sourceInvestigationId);

    List<RelatedInvestigationLinkEntity> findByTargetInvestigationId(Long targetInvestigationId);

    Optional<RelatedInvestigationLinkEntity> findBySourceInvestigationIdAndTargetInvestigationIdAndRelationshipType(
            Long sourceInvestigationId, Long targetInvestigationId, String relationshipType
    );

    boolean existsBySourceInvestigationIdAndTargetInvestigationIdAndRelationshipType(
            Long sourceInvestigationId, Long targetInvestigationId, String relationshipType
    );
}

