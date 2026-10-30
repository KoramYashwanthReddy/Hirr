package com.hyrrapp.modules.recruitment.governance.service;

import com.hyrrapp.modules.recruitment.governance.dto.AuditIntegrityReportDto;
import com.hyrrapp.modules.recruitment.governance.dto.AuditSearchRequestDto;
import com.hyrrapp.modules.recruitment.governance.dto.RecruitmentAuditLogDto;
import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentAuditLog;
import com.hyrrapp.modules.recruitment.governance.enums.AuditActorType;
import com.hyrrapp.modules.recruitment.governance.enums.AuditDataClassification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Map;

public interface RecruitmentAuditLogService {

    RecruitmentAuditLog recordAuditEvent(RecruitmentAuditLog entry);

    RecruitmentAuditLog logEvent(
            Long tenantId,
            String eventType,
            AuditActorType actorType,
            Long actorId,
            String actorEmail,
            String resourceType,
            Long resourceId,
            String action,
            String outcome,
            AuditDataClassification classification,
            String details,
            Map<String, Object> metadata,
            String correlationId);

    Page<RecruitmentAuditLogDto> searchAuditLogs(Long tenantId, AuditSearchRequestDto request, Pageable pageable);

    List<RecruitmentAuditLogDto> getResourceTimeline(Long tenantId, String resourceType, Long resourceId);

    AuditIntegrityReportDto verifyAuditChainIntegrity(Long tenantId);
}

