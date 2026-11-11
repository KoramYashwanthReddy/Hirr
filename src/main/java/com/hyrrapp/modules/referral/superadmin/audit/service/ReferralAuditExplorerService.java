package com.hyrrapp.modules.referral.superadmin.audit.service;

import com.hyrrapp.modules.referral.dto.ReferralAuditEventDto;
import com.hyrrapp.modules.referral.model.ReferralAuditEventType;
import com.hyrrapp.modules.referral.superadmin.audit.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.time.LocalDateTime;

/**
 * Service contract for Module 88: Referral Audit Explorer, Administrative Access History & Compliance Reporting.
 */
public interface ReferralAuditExplorerService {

    AuditExplorerOverviewDto getOverview(Authentication authentication, Long companyId, LocalDateTime fromDate, LocalDateTime toDate);

    Page<ReferralAuditEventDto> searchEvents(Authentication authentication, AuditSearchRequestDto searchRequest, Pageable pageable);

    ReferralAuditEventDto getEventDetail(Authentication authentication, String eventUuid);

    AuditLifecycleTimelineDto getLifecycleTimeline(Authentication authentication, String targetType, String targetReference);

    Page<PrivilegedAccessEventDto> getPrivilegedAccessHistory(Authentication authentication, AuditSearchRequestDto searchRequest, Pageable pageable);

    ComplianceReportSummaryDto generateComplianceReport(Authentication authentication, ComplianceReportRequestDto request);

    byte[] exportReportData(Authentication authentication, String reportReference);

    Page<ComplianceReportSummaryDto> getReportHistory(Authentication authentication, Long companyId, Pageable pageable);

    void recordPrivilegedAccess(
            Authentication authentication,
            ReferralAuditEventType eventType,
            String resourceType,
            Long resourceId,
            Long referralId,
            Long companyId,
            String reason,
            String details
    );
}

