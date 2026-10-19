package com.hyrrapp.modules.billing.observability.logging;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * Structured logger for billing lifecycle operations.
 * Enforces automatic sensitive data redaction and correlation logging.
 */
@Slf4j
@Component
public class BillingOperationLogger {

    public void logOperationStart(String operation, String referenceId, String tenantId) {
        String corrId = BillingCorrelationContext.getCorrelationId();
        log.info("[START] Operation: {} | Ref: {} | Tenant: {} | CorrId: {}",
                operation, referenceId, tenantId, corrId != null ? corrId : "NONE");
    }

    public void logOperationSuccess(String operation, String referenceId, Duration duration) {
        String corrId = BillingCorrelationContext.getCorrelationId();
        long millis = duration != null ? duration.toMillis() : 0L;
        log.info("[SUCCESS] Operation: {} | Ref: {} | Latency: {}ms | CorrId: {}",
                operation, referenceId, millis, corrId != null ? corrId : "NONE");
    }

    public void logOperationFailure(String operation, String referenceId, String category, Throwable error) {
        String corrId = BillingCorrelationContext.getCorrelationId();
        String safeError = BillingSensitiveDataRedactor.sanitizeExceptionMessage(error);
        log.error("[FAILURE] Operation: {} | Ref: {} | Category: {} | CorrId: {} | Error: {}",
                operation, referenceId, category, corrId != null ? corrId : "NONE", safeError);
    }

    public void logSecurityEvent(String eventType, String actor, String details) {
        String safeDetails = BillingSensitiveDataRedactor.redact(details);
        log.warn("[SECURITY_EVENT] Type: {} | Actor: {} | Details: {}", eventType, actor, safeDetails);
    }
}
