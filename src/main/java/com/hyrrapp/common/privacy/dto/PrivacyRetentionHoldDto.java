package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class PrivacyRetentionHoldDto {
    private Long id;
    private String holdId;
    private String holdName;
    private String holdType;
    private String targetSubjectIdentifier;
    private String companyScope;
    private String reason;
    private String initiatorEmail;
    private String status;
    private Instant releasedAt;
    private String releasedBy;
    private String releaseNotes;
    private Instant createdAt;
}

