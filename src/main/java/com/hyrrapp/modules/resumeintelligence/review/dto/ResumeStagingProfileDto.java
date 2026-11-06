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
}

