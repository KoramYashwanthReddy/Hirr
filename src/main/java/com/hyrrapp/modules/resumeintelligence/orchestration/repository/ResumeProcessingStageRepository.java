package com.hyrrapp.modules.resumeintelligence.orchestration.repository;

import com.hyrrapp.modules.resumeintelligence.orchestration.entity.ResumeProcessingStageEntity;
import com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeProcessingStageRepository extends JpaRepository<ResumeProcessingStageEntity, Long> {

    List<ResumeProcessingStageEntity> findByJobIdOrderBySequenceOrderAsc(Long jobId);

    Optional<ResumeProcessingStageEntity> findByJobIdAndStageType(Long jobId, ProcessingStageType stageType);

    long countByStatus(com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus status);

    List<ResumeProcessingStageEntity> findByStatus(com.hyrrapp.modules.resumeintelligence.orchestration.enums.ProcessingStageStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT s.stageType, COUNT(s) FROM ResumeProcessingStageEntity s WHERE s.status = 'FAILED' GROUP BY s.stageType")
    List<Object[]> countFailuresByStageType();

    @org.springframework.data.jpa.repository.Query("SELECT s.stageType, AVG(s.durationMs) FROM ResumeProcessingStageEntity s WHERE s.status = 'COMPLETED' AND s.durationMs > 0 GROUP BY s.stageType")
    List<Object[]> findAverageDurationByStageType();
}

