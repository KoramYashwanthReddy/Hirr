package com.hyrrapp.modules.recruitment.observability;

import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Enterprise structured operational logger for HirrApp Recruitment domain (Module 43).
 *
 * GUARANTEES:
 * 1. Emits structured log events containing correlation ID, trace ID, tenant ID, and operation name.
 * 2. Emits ONLY non-sensitive surrogate keys (companyId, jobId, applicationId).
 * 3. Never logs candidate PII (email, phone, resume text, salary numbers, passwords, auth tokens).
 * 4. Automatically passes user-controlled messages and exceptions through SensitiveDataRedactor.
 */
@Component
@Slf4j
public class RecruitmentOperationalLogger {

    public void logSuccess(String operation, Long companyId, Long jobId, Long applicationId, long durationMs, String detail) {
        setMdcTenantIfMissing(companyId);
        String sanitizedDetail = SensitiveDataRedactor.redact(detail != null ? detail : "OK");
        log.info("[RECRUITMENT-OP] operation={} | status=SUCCESS | latency={}ms | companyId={} | jobId={} | appId={} | detail={}",
                operation, durationMs, formatId(companyId), formatId(jobId), formatId(applicationId), sanitizedDetail);
    }

    public void logConflict(String operation, Long companyId, Long jobId, Long applicationId, String conflictType, String detail) {
        setMdcTenantIfMissing(companyId);
        String sanitizedDetail = SensitiveDataRedactor.redact(detail != null ? detail : conflictType);
        log.warn("[RECRUITMENT-OP] operation={} | status=CONFLICT | conflictType={} | companyId={} | jobId={} | appId={} | detail={}",
                operation, conflictType, formatId(companyId), formatId(jobId), formatId(applicationId), sanitizedDetail);
    }

    public void logValidationFailure(String operation, Long companyId, Long jobId, Long applicationId, String validationErrors) {
        setMdcTenantIfMissing(companyId);
        String sanitizedErrors = SensitiveDataRedactor.redact(validationErrors != null ? validationErrors : "Validation failed");
        log.warn("[RECRUITMENT-OP] operation={} | status=VALIDATION_FAILED | companyId={} | jobId={} | appId={} | detail={}",
                operation, formatId(companyId), formatId(jobId), formatId(applicationId), sanitizedErrors);
    }

    public void logError(String operation, Long companyId, Long jobId, Long applicationId, Throwable throwable) {
        setMdcTenantIfMissing(companyId);
        String errorClass = throwable != null ? throwable.getClass().getSimpleName() : "UnknownError";
        String errorMsg = throwable != null && throwable.getMessage() != null
                ? SensitiveDataRedactor.redact(throwable.getMessage())
                : "No message";

        log.error("[RECRUITMENT-OP] operation={} | status=ERROR | errorClass={} | companyId={} | jobId={} | appId={} | message={}",
                operation, errorClass, formatId(companyId), formatId(jobId), formatId(applicationId), errorMsg);
    }

    private void setMdcTenantIfMissing(Long companyId) {
        if (companyId != null && (MDC.get("tenantId") == null || MDC.get("tenantId").isBlank())) {
            MDC.put("tenantId", String.valueOf(companyId));
        }
    }

    private String formatId(Long id) {
        return id != null ? String.valueOf(id) : "N/A";
    }
}

