package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PrivacyAuditEventDto {

    private String eventId;
    private String requestId;
    private String policyId;
    private String holdId;
    private String eventType;
    private String actorId;
    private String actorEmail;
    private String actorRole;
    private String companyScope;
    private String action;
    private String status;
    private String detailsJson;
    private Instant createdAt;
}

