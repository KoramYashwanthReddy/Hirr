package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.IncidentNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentNoteRepository extends JpaRepository<IncidentNoteEntity, Long> {

    Optional<IncidentNoteEntity> findByNoteId(String noteId);

    List<IncidentNoteEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    long countByIncidentReference(String incidentReference);
}

