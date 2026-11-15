package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentRelationshipEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MajorIncidentRelationshipRepository extends JpaRepository<MajorIncidentRelationshipEntity, Long> {

    List<MajorIncidentRelationshipEntity> findBySourceIncidentId(Long sourceIncidentId);

    List<MajorIncidentRelationshipEntity> findByTargetIncidentId(Long targetIncidentId);

    Optional<MajorIncidentRelationshipEntity> findByRelationshipId(String relationshipId);

    boolean existsBySourceIncidentIdAndTargetIncidentIdAndRelationshipType(Long sourceIncidentId, Long targetIncidentId, String relationshipType);
}

