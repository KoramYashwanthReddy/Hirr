package com.hyrrapp.modules.resumeintelligence.provenance.repository;

import com.hyrrapp.modules.resumeintelligence.provenance.entity.ResumeExtractionProvenanceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeExtractionProvenanceRepository extends JpaRepository<ResumeExtractionProvenanceEntity, Long> {

    Optional<ResumeExtractionProvenanceEntity> findByResumeVersionId(Long resumeVersionId);

    @Query("SELECT rep FROM ResumeExtractionProvenanceEntity rep WHERE rep.document.id = :documentId ORDER BY rep.id DESC LIMIT 1")
    Optional<ResumeExtractionProvenanceEntity> findLatestByDocumentId(@Param("documentId") Long documentId);

    void deleteByResumeVersionId(Long resumeVersionId);
}

