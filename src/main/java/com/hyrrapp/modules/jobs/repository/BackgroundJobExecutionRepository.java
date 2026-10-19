package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.BackgroundJobExecutionEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BackgroundJobExecutionRepository extends JpaRepository<BackgroundJobExecutionEntity, Long> {

    List<BackgroundJobExecutionEntity> findByJobIdOrderByAttemptNumberDesc(String jobId);

    Page<BackgroundJobExecutionEntity> findByJobIdOrderByStartedAtDesc(String jobId, Pageable pageable);

    long countByJobId(String jobId);
}
