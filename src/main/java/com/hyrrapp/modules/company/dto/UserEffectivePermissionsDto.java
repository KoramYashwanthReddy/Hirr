package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserEffectivePermissionsDto {

    private Long userId;
    private String userEmail;
    private String userName;
    private String platformRole;
    private Long companyId;
    private String companyName;
    private String companyRole;
    private Set<String> permissions;

    // Direct UI capability flags
    private boolean isPlatformAdmin;
    private boolean isComplianceReviewer;
    private boolean isCompanyApplicant;
    private boolean canViewQueue;
    private boolean canViewDashboard;
    private boolean canStartStage;
    private boolean canSaveStageDraft;
    private boolean canSubmitStage;
    private boolean canUploadDocuments;
    private boolean canDownloadDocuments;
    private boolean canDeleteDocuments;
    private boolean canReviewCases;
    private boolean canRecommendDecision;
    private boolean canApproveCases;
    private boolean canRejectCases;
    private boolean canRequestChanges;
    private boolean canOverrideDecisions;
    private boolean canManageAssignments;
    private boolean canManageSla;
    private boolean canPerformBulkActions;
    private boolean canResolveDuplicates;
    private boolean canViewAuditLogs;

    public String getEmail() {
        return userEmail;
    }

    public String getRole() {
        return companyRole != null ? companyRole : platformRole;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("isReviewer")
    public boolean isReviewer() {
        return isComplianceReviewer;
    }

    public boolean isCanSubmit() {
        return canSubmitStage;
    }

    public boolean isCanApprove() {
        return canApproveCases;
    }
}
