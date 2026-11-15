package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingJobAttemptEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingJobAttemptRepository extends JpaRepository<ProcessingJobAttemptEntity, Long> {

    Optional<ProcessingJobAttemptEntity> findByAttemptId(String attemptId);

    List<ProcessingJobAttemptEntity> findByJobIdOrderByAttemptNumberAsc(String jobId);

    List<ProcessingJobAttemptEntity> findAllByOrderByStartedAtDesc();
}

