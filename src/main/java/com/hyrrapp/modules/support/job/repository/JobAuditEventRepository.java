package com.hyrrapp.modules.support.job.repository;

import com.hyrrapp.modules.support.job.entity.JobAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository("supportJobAuditEventRepository")
public interface JobAuditEventRepository extends JpaRepository<JobAuditEventEntity, String> {
    List<JobAuditEventEntity> findByJobIdOrderByCreatedAtDesc(String jobId);
}

