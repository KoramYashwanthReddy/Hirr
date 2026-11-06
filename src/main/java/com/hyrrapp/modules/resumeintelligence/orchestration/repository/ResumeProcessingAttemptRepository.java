package com.hyrrapp.modules.resumeintelligence.orchestration.repository;

import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResumeProcessingAttemptRepository extends JpaRepository<ResumeProcessingAttemptEntity, Long> {

    List<ResumeProcessingAttemptEntity> findByJobIdOrderByExecutedAtDesc(Long jobId);
}

