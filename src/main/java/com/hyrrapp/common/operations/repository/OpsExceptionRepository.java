package com.hyrrapp.common.operations.repository;

import com.hyrrapp.common.operations.entity.OpsExceptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OpsExceptionRepository extends JpaRepository<OpsExceptionEntity, Long> {

    Optional<OpsExceptionEntity> findByExceptionId(String exceptionId);

    List<OpsExceptionEntity> findByAssessmentId(String assessmentId);

    List<OpsExceptionEntity> findByStatus(String status);

    Optional<OpsExceptionEntity> findByAssessmentIdAndItemIdAndStatus(String assessmentId, String itemId, String status);

    List<OpsExceptionEntity> findAllByOrderByCreatedAtDesc();
}

