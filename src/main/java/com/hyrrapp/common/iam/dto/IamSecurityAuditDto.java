package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IamSecurityAuditDto {
    private String auditId;
    private String eventType;
    private Long actorId;
    private String actorEmail;
    private Long targetId;
    private String targetEmail;
    private String operationScope;
    private String outcome;
    private String details;
    private String eventDigestSha256;
    private Instant createdAt;
}

