package com.hyrrapp.modules.support.team.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportTeamAuditLogDto {
    private String auditId;
    private String entityType;
    private String entityId;
    private String teamId;
    private Long userId;
    private String action;
    private String previousState;
    private String newState;
    private String actingAdmin;
    private String reason;
    private String timestamp;
}

