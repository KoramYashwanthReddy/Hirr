package com.hyrrapp.modules.integration.governance.dto;

import com.hyrrapp.modules.integration.governance.model.GovernanceEventSeverity;
import com.hyrrapp.modules.integration.governance.model.GovernanceEventType;
import com.hyrrapp.modules.integration.governance.model.GovernanceOutcome;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordAuditEventRequest {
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
    private Boolean legalHold;
}
