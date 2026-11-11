package com.hyrrapp.modules.referral.privacy.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestStatus;
import com.hyrrapp.modules.referral.privacy.enums.ReferralPrivacyRequestType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReferralPrivacyRequestDto {

    private Long id;
    private String requestRef;
    private ReferralPrivacyRequestType requestType;
    private ReferralPrivacyRequestStatus status;
    private Long candidateUserId;
    private String candidateEmail;
    private Long companyId;
    private String reason;
    private String rejectionReason;
    private boolean legalHoldBlocked;
    private int anonymizedRecordsCount;
    private int purgedFilesCount;
    private String idempotencyKey;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime completedAt;
}

