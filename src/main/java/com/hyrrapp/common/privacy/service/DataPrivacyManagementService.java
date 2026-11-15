package com.hyrrapp.common.privacy.service;

import com.hyrrapp.common.privacy.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;

public interface DataPrivacyManagementService {

    PrivacyCatalogDto getCatalog();

    PrivacySummaryDto getSummary();

    List<PrivacyDataCategoryDto> getDataCategories();

    List<DataRetentionPolicyDto> getRetentionPolicies();

    DataRetentionPolicyDto createRetentionPolicy(CreateRetentionPolicyRequest request, UserPrincipal actor, String ipAddress);

    List<PrivacyRequestDto> getPrivacyRequests(String requestType, String status);

    PrivacyRequestDto submitPrivacyRequest(SubmitPrivacyRequestDto dto, UserPrincipal actor, String ipAddress);

    List<PrivacyDeletionPlanDto> getDeletionPlans();

    PrivacyDeletionPlanDto generateDeletionPreview(String targetSubjectIdentifier, String actionType, UserPrincipal actor, String ipAddress);

    PrivacyDeletionPlanDto executeDeletionOrAnonymization(String planId, UserPrincipal actor, String ipAddress);

    List<PrivacyRetentionHoldDto> getRetentionHolds(String status);

    PrivacyRetentionHoldDto createRetentionHold(CreateRetentionHoldRequest request, UserPrincipal actor, String ipAddress);

    PrivacyRetentionHoldDto releaseRetentionHold(String holdId, String releaseNotes, UserPrincipal actor, String ipAddress);

    List<PrivacyAuditDto> getAuditLedger();
}

