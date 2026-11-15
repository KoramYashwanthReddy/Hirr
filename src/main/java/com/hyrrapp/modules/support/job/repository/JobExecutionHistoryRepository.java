package com.hyrrapp.modules.support.job.repository;

import com.hyrrapp.modules.support.job.entity.JobExecutionHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportJobExecutionHistoryRepository")
public interface JobExecutionHistoryRepository extends JpaRepository<JobExecutionHistoryEntity, String> {
    List<JobExecutionHistoryEntity> findByJobIdOrderByAttemptNumberAsc(String jobId);
}

