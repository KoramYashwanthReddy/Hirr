package com.hyrrapp.modules.resumeintelligence.review.dto;

import com.hyrrapp.modules.resumeintelligence.review.enums.ReviewWorkflowStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeStagingProfileDto {
    private Long id;
    private String stagingKey;
    private Long resumeVersionId;
    private Integer versionNumber;
    private Long documentId;
    private String documentFilename;
    private Long candidateId;
    private ReviewWorkflowStatus status;
    private int revisionNumber;
    private StagedProfileData extractedData;
    private StagedProfileData editedData;
    private StagedProfileData approvedData;
    private List<ProfileConflictDto> conflicts;
    private String rejectionReason;
    private Long reviewedById;
    private Long approvedById;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime supersededAt;
    private List<ReviewAuditEventDto> auditEvents;

    @com.fasterxml.jackson.annotation.JsonProperty("stagingId")
    public Long getStagingId() {
        return id;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("fullName")
    public String getFullName() {
        if (editedData != null && editedData.getPersonalInfo() != null && editedData.getPersonalInfo().getFullName() != null) {
            return editedData.getPersonalInfo().getFullName();
        }
        if (extractedData != null && extractedData.getPersonalInfo() != null) {
            return extractedData.getPersonalInfo().getFullName();
        }
        return null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("email")
    public String getEmail() {
        if (editedData != null && editedData.getPersonalInfo() != null && editedData.getPersonalInfo().getEmail() != null) {
            return editedData.getPersonalInfo().getEmail();
        }
        if (extractedData != null && extractedData.getPersonalInfo() != null) {
            return extractedData.getPersonalInfo().getEmail();
        }
        return null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("phoneNumber")
    public String getPhoneNumber() {
        if (editedData != null && editedData.getPersonalInfo() != null && editedData.getPersonalInfo().getPhone() != null) {
            return editedData.getPersonalInfo().getPhone();
        }
        if (extractedData != null && extractedData.getPersonalInfo() != null) {
            return extractedData.getPersonalInfo().getPhone();
        }
        return null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("city")
    public String getCity() {
        if (editedData != null && editedData.getPersonalInfo() != null && editedData.getPersonalInfo().getCity() != null) {
            return editedData.getPersonalInfo().getCity();
        }
        if (extractedData != null && extractedData.getPersonalInfo() != null) {
            return extractedData.getPersonalInfo().getCity();
        }
        return null;
    }

    @com.fasterxml.jackson.annotation.JsonProperty("professionalHeadline")
    public String getProfessionalHeadline() {
        if (editedData != null && editedData.getPersonalInfo() != null && editedData.getPersonalInfo().getHeadline() != null) {
            return editedData.getPersonalInfo().getHeadline();
        }
        if (extractedData != null && extractedData.getPersonalInfo() != null) {
            return extractedData.getPersonalInfo().getHeadline();
        }
        return null;
    }
}

