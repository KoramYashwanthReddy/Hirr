package com.hyrrapp.modules.billing.audit.dto;

import com.hyrrapp.modules.billing.audit.AuditActionOutcome;
import com.hyrrapp.modules.billing.audit.AuditActorType;
import com.hyrrapp.modules.billing.audit.AuditEventCategory;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BillingAuditEventRequest {

    private Long actorId;
    private String actorEmail;
    private String actorRole;
    @Builder.Default
    private AuditActorType actorType = AuditActorType.USER;
    private Long tenantId;
    private Long billingAccountId;
    private Long organizationId;
    @Builder.Default
    private AuditEventCategory eventCategory = AuditEventCategory.SUBSCRIPTION;
    private String action;
    private String targetEntity;
    private String targetEntityId;
    @Builder.Default
    private AuditActionOutcome outcome = AuditActionOutcome.SUCCESS;
    @Builder.Default
    private String severity = "INFO";
    private String safeSummary;
    private String reason;
    private String ipAddress;
    private String correlationId;
    private String causationId;
    private String idempotencyKey;
    private String diffJson;
    private String metadataJson;
}
