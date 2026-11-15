package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LegalHoldDto {

    private String holdId;
    private String holdName;
    private String targetResourceType;
    private String targetIdentifier;
    private String companyScope;
    private String reason;
    private String initiatorEmail;
    private String status;
    private Instant createdAt;
    private Instant releasedAt;
    private String releasedBy;
    private String releaseNotes;
}

