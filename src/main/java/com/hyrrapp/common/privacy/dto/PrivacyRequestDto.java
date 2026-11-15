package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class PrivacyRequestDto {
    private Long id;
    private String requestId;
    private String requestType;
    private String subjectIdentifier;
    private String requesterEmail;
    private String companyScope;
    private String categoryCode;
    private String status;
    private Boolean isVerified;
    private String reason;
    private String rejectionReason;
    private String processedBy;
    private Instant requestedAt;
    private Instant completedAt;
}

