package com.hyrrapp.modules.recruitment.governance.dto;

import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestStatus;
import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidatePrivacyRequestDto {
    private Long id;
    private String requestRef;
    private Long candidateId;
    private String candidateEmail;
    private Long tenantId;
    private PrivacyRequestType requestType;
    private PrivacyRequestStatus status;
    private String rejectionReason;
    private Boolean legalHoldBlocked;
    private String exportFileUrl;
    private LocalDateTime exportExpiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime completedAt;
}

