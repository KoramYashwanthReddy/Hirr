package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.ScheduledJobExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Module 24: Execution audit repository for background jobs.
 */
@Repository
public interface ScheduledJobExecutionRepository extends JpaRepository<ScheduledJobExecution, Long> {

    List<ScheduledJobExecution> findByJobIdOrderByAttemptNumberAsc(Long jobId);
}

