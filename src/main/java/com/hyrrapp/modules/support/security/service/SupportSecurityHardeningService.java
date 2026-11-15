package com.hyrrapp.modules.support.security.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.security.dto.*;

import java.util.List;

public interface SupportSecurityHardeningService {

    SecurityPostureSummaryDto getSecurityPostureSummary();

    List<SecurityFindingDto> listSecurityFindings(String status, String severity);

    SecurityFindingDto getSecurityFinding(String findingId);

    SecurityFindingDto verifyFinding(String findingId, VerifyFindingRequest request, UserPrincipal principal);

    List<SecurityAuditEventDto> listSecurityAuditEvents(String eventType, String severity, String companyScope, int page, int size);

    EvaluateAccessResponse evaluateAccess(EvaluateAccessRequest request, UserPrincipal principal, String authorizedCompanyScope);

    void recordSecurityViolation(RecordSecurityViolationRequest request);
}

