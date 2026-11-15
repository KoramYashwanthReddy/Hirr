package com.hyrrapp.modules.support.identity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportRoleAuditLogDto {
    private String auditId;
    private String assignmentId;
    private Long userId;
    private String action;
    private String previousStatus;
    private String newStatus;
    private String actingAdmin;
    private String reason;
    private String timestamp;
}

