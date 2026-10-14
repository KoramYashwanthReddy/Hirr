package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GovernanceAuditLogDto {
    private Long id;
    private Long sequenceNumber;
    private String previousHash;
    private String recordHash;
    private GovernanceEventType eventType;
    private GovernanceEventSeverity severity;
    private Long actorUserId;
    private String actorEmail;
    private String actorRole;
    private Long companyId;
    private IntegrationScope scope;
    private String resourceType;
    private String resourceId;
    private String correlationId;
    private String clientIp;
    private String actionSummary;
    private String detailsJson;
    private GovernanceOutcome outcome;
    private String justification;
    private Boolean isImmutable;
    private Boolean legalHold;
    private LocalDateTime createdAt;
}
