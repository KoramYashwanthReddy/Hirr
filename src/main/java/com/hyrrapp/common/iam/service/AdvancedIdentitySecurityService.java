package com.hyrrapp.common.iam.service;

import com.hyrrapp.common.iam.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface AdvancedIdentitySecurityService {
    IamSecurityCatalogDto getCatalog();
    IamSecuritySummaryDto getSummary();
    List<PrivilegedOperationPolicyDto> getPolicies();
    StepUpAuthTokenDto initiateStepUpReauth(String operationScope, UserPrincipal principal);
    StepUpAuthTokenDto verifyStepUpReauth(StepUpReauthVerifyRequest request, UserPrincipal principal, String clientIp);
    PrivilegedAccessRequestDto requestPrivilegedAccess(CreatePrivilegedAccessRequest request, UserPrincipal requester);
    PrivilegedAccessRequestDto approvePrivilegedAccess(String requestId, UserPrincipal approver);
    void assignPrivilegedRole(PrivilegedRoleAssignmentRequest request, UserPrincipal actor);
    void assertPrivilegedOperation(String operationCode, UserPrincipal actor, Long targetUserId, String stepUpToken);
    void assertAccountActive(Long userId);
    void revokeAllUserSessionsOnCredentialChange(Long userId, String reason);
    List<IamSecurityAuditDto> getAuditLedger();
    UserSecurityProfileDto getUserSecurityProfile(Long userId);
}

