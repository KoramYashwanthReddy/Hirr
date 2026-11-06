package com.hyrrapp.modules.resumeintelligence.timeline.repository;

import com.hyrrapp.modules.resumeintelligence.timeline.entity.ResumeEmploymentTimelineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeEmploymentTimelineRepository extends JpaRepository<ResumeEmploymentTimelineEntity, Long> {

    Optional<ResumeEmploymentTimelineEntity> findByResumeVersionId(Long resumeVersionId);

    @Query("SELECT ret FROM ResumeEmploymentTimelineEntity ret WHERE ret.document.id = :documentId ORDER BY ret.id DESC LIMIT 1")
    Optional<ResumeEmploymentTimelineEntity> findLatestByDocumentId(@Param("documentId") Long documentId);

    void deleteByResumeVersionId(Long resumeVersionId);
}

