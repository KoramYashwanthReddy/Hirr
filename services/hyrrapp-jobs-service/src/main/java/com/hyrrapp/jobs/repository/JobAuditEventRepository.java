package com.hyrrapp.jobs.repository;

import com.hyrrapp.jobs.model.JobAuditEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface JobAuditEventRepository extends JpaRepository<JobAuditEvent, Long> {

    List<JobAuditEvent> findByJobIdOrderByTimestampDesc(Long jobId);

    Page<JobAuditEvent> findByCompanyIdOrderByTimestampDesc(Long companyId, Pageable pageable);
}
