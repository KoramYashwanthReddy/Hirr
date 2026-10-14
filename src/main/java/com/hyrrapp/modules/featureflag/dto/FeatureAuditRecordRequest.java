package com.hyrrapp.modules.featureflag.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureAuditRecordRequest {

    private String eventType; // CONFIG_CHANGE, SECURITY_EVENT, EVALUATION_ERROR, INTEGRITY_CHECK
    private String action; // e.g. FEATURE_FLAG_CREATED
    private String outcome; // SUCCESS, FAILURE, DENIED
    private Long actorId;
    private String actorEmail;
    private String actorRole;
    private String resourceType; // FEATURE_FLAG, ENVIRONMENT, TARGETING_RULE, ROLLOUT, FEATURE_SCHEDULE, COMPANY_OVERRIDE, FEATURE_DEPENDENCY, SECURITY_EVENT
    private String resourceId;
    private String featureKey;
    private String environmentKey;
    private Long companyId;
    private String correlationId;
    private String ipAddress;
    private Object beforeState;
    private Object afterState;
    private String changeSummary;
    private String reason;
    private String failureCategory;
}
