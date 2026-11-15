package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsReadinessItemResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsReadinessItemResultRepository extends JpaRepository<OpsReadinessItemResultEntity, Long> {

    Optional<OpsReadinessItemResultEntity> findByResultId(String resultId);

    List<OpsReadinessItemResultEntity> findByAssessmentAssessmentId(String assessmentId);

    Optional<OpsReadinessItemResultEntity> findByAssessmentAssessmentIdAndItemId(String assessmentId, String itemId);
}

