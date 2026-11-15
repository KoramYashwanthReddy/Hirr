package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportIncidentNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportIncidentNoteRepository extends JpaRepository<SupportIncidentNoteEntity, Long> {

    List<SupportIncidentNoteEntity> findByIncidentReferenceOrderByCreatedAtDesc(String incidentReference);

    List<SupportIncidentNoteEntity> findByIncidentReferenceAndIsRestrictedFalseOrderByCreatedAtDesc(String incidentReference);
}

