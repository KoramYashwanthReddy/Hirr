package com.hyrrapp.governance.service;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.dto.AuditLogResponse;
import com.hyrrapp.governance.dto.AuditLogStatsResponse;
import com.hyrrapp.governance.dto.CreateAuditLogRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface AuditLogService {

    AuditLogResponse recordAuditLog(CreateAuditLogRequest request);

    Page<AuditLogResponse> getAuditLogs(
            String actorEmail,
            String action,
            String outcome,
            String severity,
            Long tenantId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable
    );

    AuditLogResponse getAuditLogById(Long id);

    AuditLogStatsResponse getAuditStats();

    AuditIntegrityVerificationResultDto verifyChainIntegrity();

    byte[] exportAuditLogsCsv();
}
