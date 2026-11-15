package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentAssignmentHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MajorIncidentAssignmentHistoryRepository extends JpaRepository<MajorIncidentAssignmentHistoryEntity, Long> {

    List<MajorIncidentAssignmentHistoryEntity> findByIncidentIdOrderByAssignedAtDesc(Long incidentId);
}

