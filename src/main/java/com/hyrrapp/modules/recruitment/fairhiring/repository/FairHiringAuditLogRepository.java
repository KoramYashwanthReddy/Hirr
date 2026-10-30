package com.hyrrapp.modules.recruitment.fairhiring.repository;

import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FairHiringAuditLogRepository extends JpaRepository<FairHiringAuditLog, Long> {

    List<FairHiringAuditLog> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<FairHiringAuditLog> findByJobIdOrderByCreatedAtDesc(Long jobId);

    List<FairHiringAuditLog> findByApplicationIdOrderByCreatedAtDesc(Long applicationId);
}
