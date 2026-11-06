package com.hyrrapp.modules.resumeintelligence.versioning.repository;

import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersionAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResumeVersionAuditRepository extends JpaRepository<ResumeVersionAuditEntity, Long> {

    List<ResumeVersionAuditEntity> findByResumeVersionIdOrderByCreatedAtDesc(Long resumeVersionId);

    List<ResumeVersionAuditEntity> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);
}

