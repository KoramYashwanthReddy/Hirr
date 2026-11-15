package com.hyrrapp.modules.support.privacy.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.privacy.dto.*;

import java.util.List;

public interface SupportPrivacyLifecycleService {

    PrivacyRequestSummaryDto createPrivacyRequest(CreatePrivacyRequest request, UserPrincipal principal);

    List<PrivacyRequestSummaryDto> listPrivacyRequests(String companyScope, String status, UserPrincipal principal);

    PrivacyRequestSummaryDto getPrivacyRequest(String requestId, UserPrincipal principal);

    PrivacyRequestSummaryDto verifyIdentity(String requestId, VerifyPrivacyIdentityRequest request, UserPrincipal principal);

    PrivacyRequestSummaryDto reviewPrivacyRequest(String requestId, ReviewPrivacyRequest review, UserPrincipal principal);

    PrivacyRequestSummaryDto processPrivacyRequest(String requestId, ProcessPrivacyRequest process, UserPrincipal principal);

    DataDiscoverySummaryDto discoverPersonalData(String subjectIdentifier, String companyScope, UserPrincipal principal);

    List<RetentionPolicyDto> listRetentionPolicies(String companyScope, UserPrincipal principal);

    RetentionPolicyDto createOrUpdateRetentionPolicy(CreateRetentionPolicyRequest request, UserPrincipal principal);

    RetentionEvaluationResultDto evaluateRetentionPolicy(String policyId, UserPrincipal principal);

    RetentionExecutionResultDto executeRetentionPolicy(String policyId, ExecuteRetentionRequest request, UserPrincipal principal);

    List<LegalHoldDto> listLegalHolds(String companyScope, String status, UserPrincipal principal);

    LegalHoldDto createLegalHold(CreateLegalHoldRequest request, UserPrincipal principal);

    LegalHoldDto releaseLegalHold(String holdId, ReleaseLegalHoldRequest request, UserPrincipal principal);

    List<PrivacyAuditEventDto> listAuditEvents(String companyScope, String requestId, UserPrincipal principal);

    PrivacyCatalogDto getPrivacyCatalog();
}

