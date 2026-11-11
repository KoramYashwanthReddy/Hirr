package com.hyrrapp.modules.referral.superadmin.audit.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedAccessEventDto {

    private Long id;
    private String eventUuid;
    private Long actorUserId;
    private String actorDisplayName;
    private String actorEmailMasked;
    private String actorRole;
    private String actionCategory;
    private String eventType;
    private String eventDisplayName;
    private String targetResourceType;
    private Long targetResourceId;
    private Long companyId;
    private String outcome;
    private String changeSummary;
    private String adminReason;
    private String correlationId;
    private String ipAddress;
    private LocalDateTime occurredAt;
}

