package com.hyrrapp.modules.support.audit.platform.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.audit.platform.dto.*;
import com.hyrrapp.modules.support.audit.platform.entity.SupportAuditPlatformEventEntity;

import java.util.List;

public interface SupportAuditPlatformService {

    SupportAuditEventDto recordEvent(RecordAuditEventRequest request, UserPrincipal principal);

    void stampIntegrity(SupportAuditPlatformEventEntity entity);

    String computeRecordHash(SupportAuditPlatformEventEntity entity, String previousHash);

    AuditEventPageResponse searchAuditEvents(SearchAuditEventsRequest request, UserPrincipal principal);

    SupportAuditEventDto getAuditEvent(String eventId, UserPrincipal principal);

    SensitiveAccessSummaryDto getSensitiveAccessSummary(String companyScope, Integer days, UserPrincipal principal);

    List<SuspiciousAlertDto> listSuspiciousAlerts(String status, String severity, String companyScope, UserPrincipal principal);

    SuspiciousAlertDto getSuspiciousAlert(String alertId, UserPrincipal principal);

    SuspiciousAlertDto updateAlertStatus(String alertId, UpdateAlertStatusRequest request, UserPrincipal principal);

    AuditIntegrityRunDto runIntegrityVerification(TriggerIntegrityVerificationRequest request, UserPrincipal principal);

    AuditIntegrityRunDto getIntegrityRun(String runId, UserPrincipal principal);

    List<AuditIntegrityRunDto> listRecentIntegrityRuns(String partitionKey, UserPrincipal principal);

    List<AuditDetectionRuleDto> listDetectionRules(UserPrincipal principal);

    AuditDetectionRuleDto updateDetectionRule(String ruleId, UpdateDetectionRuleRequest request, UserPrincipal principal);

    AuditPlatformCatalogDto getCatalog();
}

