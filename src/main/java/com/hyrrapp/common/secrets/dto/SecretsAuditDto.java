package com.hyrrapp.common.secrets.dto;

import lombok.*;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SecretsAuditDto {
    private String eventId;
    private String secretKey;
    private String action;
    private String actorUsername;
    private String actorRole;
    private String ipAddress;
    private String outcome;
    private String details;
    private String payloadSha256;
    private Instant createdAt;
}

