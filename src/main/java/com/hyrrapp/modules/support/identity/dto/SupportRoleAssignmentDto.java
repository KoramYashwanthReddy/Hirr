package com.hyrrapp.modules.support.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoleAssignmentDto {
    private String assignmentId;
    private Long userId;
    private String userEmail;
    private String supportRole;
    private String scopeType;
    private String scopeId;
    private String status;
    private String effectiveFrom;
    private String expiresAt;
    private String assignmentReason;
    private String assignedBy;
    private String suspendedBy;
    private String suspensionReason;
    private String revokedBy;
    private String revocationReason;
    private String createdAt;
}

