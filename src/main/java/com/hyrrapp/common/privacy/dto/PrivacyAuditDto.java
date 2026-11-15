package com.hyrrapp.common.privacy.dto;

import lombok.Builder;
import lombok.Data;
import java.time.Instant;

@Data
@Builder
public class PrivacyAuditDto {
    private Long id;
    private String eventId;
    private String eventType;
    private String entityType;
    private String entityIdentifier;
    private String actorEmail;
    private String actorRole;
    private String companyScope;
    private String action;
    private String status;
    private String detailsJson;
    private String sha256Hash;
    private Instant createdAt;
}

