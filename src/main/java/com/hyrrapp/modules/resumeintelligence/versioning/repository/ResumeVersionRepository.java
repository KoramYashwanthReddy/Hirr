package com.hyrrapp.modules.resumeintelligence.versioning.repository;

import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeVersionRepository extends JpaRepository<ResumeVersion, Long> {

    List<ResumeVersion> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<ResumeVersion> findByRootDocumentIdOrderByVersionNumberAsc(Long rootDocumentId);

    Optional<ResumeVersion> findByRootDocumentIdAndVersionNumber(Long rootDocumentId, Integer versionNumber);

    Optional<ResumeVersion> findByDocumentId(Long documentId);

    Optional<ResumeVersion> findByCandidateIdAndDocumentId(Long candidateId, Long documentId);

    Optional<ResumeVersion> findByRootDocumentIdAndCurrentTrue(Long rootDocumentId);

    Optional<ResumeVersion> findByCandidateIdAndCurrentTrue(Long candidateId);

    Optional<ResumeVersion> findByCandidateIdAndFileChecksum(Long candidateId, String fileChecksum);

    @Query("SELECT MAX(rv.versionNumber) FROM ResumeVersion rv WHERE rv.rootDocumentId = :rootDocId")
    Integer findMaxVersionNumberByRootDocumentId(@Param("rootDocId") Long rootDocId);

    @Modifying
    @Query("UPDATE ResumeVersion rv SET rv.current = false WHERE rv.rootDocumentId = :rootDocId AND rv.current = true")
    void unsetCurrentForRootDocument(@Param("rootDocId") Long rootDocId);
}

