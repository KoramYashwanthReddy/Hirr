package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyVerificationFullResponse {
    private Long companyId;
    private String companyName;
    private String legalRegisteredName;
    private String companyType;
    private String domain;
    private String website;
    private String email;
    private String phone;
    private String address;
    private String cityStateZip;
    private String country;
    private String industry;
    private String companySize;
    private String description;

    private String pan;
    private String cin;
    private String gst;

    private String contactPersonName;
    private String contactJobTitle;
    private String contactEmail;
    private String contactPhone;

    private String overallStatus;
    private String overallStatusBadgeClass;
    private String submittedAtFormatted;
    private String submittedAtDetailed;
    private int currentStep;

    private boolean emailVerified;
    private boolean domainMatched;
    private boolean websiteVerified;
    private String riskLevel;
    private Integer riskScore;

    private List<StepperStepDto> stepperSteps;
    private StatusNoticeDto statusNotice;
    private List<ChecklistItemDto> checklist;
    private List<DocumentItemDto> documents;
    private List<NextStepDto> nextSteps;
    private List<ActivityLogDto> activities;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StepperStepDto {
        private int stepNumber;
        private String title;
        private String statusText; // Completed, In Progress, Pending
        private String state; // completed, active, pending
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusNoticeDto {
        private String title;
        private String description;
        private String submittedTimestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChecklistItemDto {
        private String title;
        private String description;
        private String statusText; // Completed, In Review, Action Required, Pending
        private String badgeClass; // badge-success, badge-amber, badge-primary
        private String actionText; // View, Pending
        private String targetTab; // details, documents, activity
        private String iconType; // building, file, user, mail, check
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DocumentItemDto {
        private Long id;
        private String fileName;
        private String fileSize;
        private String uploadedAtFormatted;
        private String status; // Verified, Under Review, Rejected
        private String badgeClass; // pill-badge-green, pill-badge-amber, pill-badge-red
        private String downloadUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class NextStepDto {
        private String title;
        private String description;
        private String icon; // clock, mail, sparkle
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ActivityLogDto {
        private String title;
        private String timestampFormatted;
        private String description;
        private String dotColor; // #3b82f6, #10b981, #f59e0b
    }
}
