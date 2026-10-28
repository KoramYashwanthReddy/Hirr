package com.hyrrapp.modules.jobs.dto;

import com.hyrrapp.modules.jobs.enums.PosterVerificationStatus;
import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PosterVerificationResponse {
    private Long id;
    private Long userId;
    private PosterVerificationStatus status;
    private String statusDisplayName;
    private String professionalTitle;
    private String organizationOrBusinessName;
    private String websiteUrl;
    private String linkedinUrl;
    private String verificationMethod;
    private String workEmail;
    private boolean workEmailVerified;
    private String submissionNotes;
    private String rejectionReason;
    private String adminNotes;
    private LocalDateTime submittedAt;
    private Long reviewedByUserId;
    private LocalDateTime reviewedAt;
    private LocalDateTime expiresAt;
    private boolean canDraft;
    private boolean canPublish;
    private String nextStep;
    private Long version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
