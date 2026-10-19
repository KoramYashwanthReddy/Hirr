package com.hyrrapp.modules.billing.audit;

public enum AuditActorType {
    USER,
    COMPANY_OWNER,
    COMPANY_ADMIN,
    SUPER_ADMIN,
    SYSTEM,
    SCHEDULED_JOB,
    WEBHOOK_PROCESSOR,
    INTERNAL_SERVICE
}
