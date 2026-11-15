package com.hyrrapp.modules.support.audit.platform.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordAuditEventRequest {

    @NotBlank(message = "Event type is required")
    private String eventType;

    @NotBlank(message = "Event category is required")
    private String eventCategory; // AUTHENTICATION, AUTHORIZATION, SENSITIVE_ACCESS, ADMINISTRATIVE_CHANGE, DATA_EXPORT, PRIVACY_OPERATION, RETENTION_OPERATION, SECURITY_CONFIGURATION, AUDIT_ACCESS, INTEGRITY_VERIFICATION

    private String actorType; // USER, ADMIN, SUPPORT_AGENT, SYSTEM, ANONYMOUS
    private String actorEmail; // If passed by server worker, else resolved from SecurityContext
    private String companyScope;

    @NotBlank(message = "Target resource type is required")
    private String targetResourceType;

    @NotBlank(message = "Target resource ID is required")
    private String targetResourceId;

    @NotBlank(message = "Action is required")
    private String action;

    private String outcome; // SUCCESS, DENIED, FAILURE, PARTIAL, PENDING
    private String reason;
    private String requestCorrelationId;
    private String sourceIp;
    private Map<String, Object> diff;
    private Map<String, Object> metadata;
    private String chainPartitionKey; // Defaults to GLOBAL or companyScope
}

