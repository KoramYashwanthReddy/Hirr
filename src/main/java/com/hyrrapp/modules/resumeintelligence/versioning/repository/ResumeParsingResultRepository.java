package com.hyrrapp.modules.resumeintelligence.versioning.repository;

import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface ResumeParsingResultRepository extends JpaRepository<ResumeParsingResultEntity, Long> {

    Optional<ResumeParsingResultEntity> findByResumeVersionId(Long resumeVersionId);

    Optional<ResumeParsingResultEntity> findByCandidateIdAndResumeVersionId(Long candidateId, Long resumeVersionId);
}

