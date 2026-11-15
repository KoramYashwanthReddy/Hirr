package com.hyrrapp.common.iam.dto;

import lombok.*;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedAccessRequestDto {
    private String requestId;
    private Long requesterId;
    private String requesterEmail;
    private Long targetUserId;
    private String targetUserEmail;
    private String requestedRole;
    private String status;
    private Long approverId;
    private String approverEmail;
    private String approvalDecision;
    private String purpose;
    private Instant createdAt;
    private Instant expiresAt;
}

