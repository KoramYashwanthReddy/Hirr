package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentTaskEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MajorIncidentTaskRepository extends JpaRepository<MajorIncidentTaskEntity, Long> {

    List<MajorIncidentTaskEntity> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);

    Optional<MajorIncidentTaskEntity> findByTaskReference(String taskReference);

    long countByIncidentId(Long incidentId);

    long countByIncidentIdAndStatus(Long incidentId, String status);
}

