package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MajorIncidentNoteRepository extends JpaRepository<MajorIncidentNoteEntity, Long> {

    List<MajorIncidentNoteEntity> findByIncidentIdOrderByCreatedAtDesc(Long incidentId);
}

