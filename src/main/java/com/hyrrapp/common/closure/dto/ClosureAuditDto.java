package com.hyrrapp.common.closure.dto;

import lombok.*;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClosureAuditDto {
    private String eventId;
    private String entityType;
    private String entityId;
    private String action;
    private String actor;
    private String details;
    private String eventDigestSha256;
    private String tenantId;
    private Instant createdAt;
}

