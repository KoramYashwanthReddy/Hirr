package com.hyrrapp.modules.jobs.trust;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.dto.JobRecruiterDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 32 Canonical Trust & Verification Evidence DTO.
 * Provides transparent, grounded evidence across:
 * - Employer Identity and Verification
 * - Recruiter Identity and Authorization
 * - Job Authenticity and Moderation Status
 * - Limitations and Disclaimers
 * Strictly excludes internal risk scores, administrative comments, private documents, or tax IDs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobVerificationEvidenceDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;
    private Long companyId;
    private String companyName;

    // 1. Employer Identity & Verification Evidence
    private EmployerVerificationEvidence employerVerification;

    // 2. Recruiter Identity & Authorization Evidence
    private RecruiterAuthorizationEvidence recruiterAuthorization;

    // 3. Job Authenticity & Moderation Evidence
    private JobAuthenticityEvidence jobAuthenticity;

    // Candidate-Safe Summary Badge & Assessment
    private String trustBadgeLabel;
    private String overallAssessment;
    private Boolean hasConflictingSignals;

    @Builder.Default
    private List<String> reasonCodes = new ArrayList<>();

    @Builder.Default
    private List<TrustProvenanceRecord> provenanceRecords = new ArrayList<>();

    private LocalDateTime evaluatedAt;

    public JobRecruiterDto getRecruiterSummary() {
        if (recruiterAuthorization == null || !Boolean.TRUE.equals(recruiterAuthorization.getHasRecruiter())) {
            return null;
        }
        return JobRecruiterDto.builder()
                .name(recruiterAuthorization.getName())
                .title(recruiterAuthorization.getTitle())
                .companyName(recruiterAuthorization.getCompanyName())
                .authorizationStatus(recruiterAuthorization.getAuthorizationStatus())
                .authorizationBadge(recruiterAuthorization.getAuthorizationBadge())
                .isAuthorized(recruiterAuthorization.getIsAuthorized())
                .avatarUrl(recruiterAuthorization.getAvatarUrl())
                .build();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class EmployerVerificationEvidence implements Serializable {
        private String status; // VERIFIED, PENDING_REVIEW, UNVERIFIED, REJECTED, SUSPENDED
        private String badgeText;
        private Boolean isVerified;
        private Boolean emailDomainVerified;
        private Boolean businessWebsiteVerified;
        private Boolean domainMatched;
        private LocalDateTime verifiedAt;
        private String reviewMethod;
        private String limitations;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RecruiterAuthorizationEvidence implements Serializable {
        private Boolean hasRecruiter;
        private String name;
        private String title;
        private String companyName;
        private String authorizationStatus; // AUTHORIZED, PENDING_INVITATION, REVOKED, NOT_SPECIFIED
        private String authorizationBadge;
        private Boolean isAuthorized;
        private String role;
        private LocalDateTime joinedAt;
        private String identityVerificationStatus;
        private String avatarUrl;
        private String limitations;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class JobAuthenticityEvidence implements Serializable {
        private String authenticityStatus; // AUTHENTICITY_CONFIRMED, UNDER_REVIEW, RESTRICTED, UNAPPROVED
        private String badgeText;
        private Boolean isAuthenticityConfirmed;
        private String approvalStatus; // APPROVED, PENDING_APPROVAL, REJECTED
        private String lifecycleStatus; // ACTIVE, CLOSED, EXPIRED, PAUSED
        private LocalDateTime publishedAt;
        private Boolean isDirectEmployerPost;
        private String limitations;
    }
}

