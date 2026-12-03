package com.hyrrapp.modules.auth.audit;

import com.hyrrapp.common.audit.dto.RecordAuditEventRequest;
import com.hyrrapp.common.audit.service.EnterpriseAuditIntegrityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthenticationAuditPersistenceService {

    private final EnterpriseAuditIntegrityService auditService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String eventType, String maskedPrincipal, String outcome, String correlationId,
                       String clientIp, String userAgent, String details) {
        String safeCorrelationId = bounded(correlationId, 128, "uncorrelated");
        RecordAuditEventRequest request = RecordAuditEventRequest.builder()
                .eventType("IAM_" + bounded(eventType, 56, "UNKNOWN"))
                .eventCategory("AUTHENTICATION")
                .actorType("anonymous".equals(maskedPrincipal) ? "SYSTEM" : "USER")
                .actorEmail(bounded(maskedPrincipal, 255, "anonymous"))
                .companyScope("GLOBAL")
                .targetResourceType("AUTHENTICATION")
                .targetResourceId(bounded(eventType, 255, "UNKNOWN"))
                .action(bounded(eventType, 64, "UNKNOWN"))
                .outcome(bounded(outcome, 32, "UNKNOWN"))
                .reason(bounded(details, 2000, ""))
                .correlationId(safeCorrelationId)
                .sourceComponent("AUTH_SERVICE")
                .metadata(Map.of("clientIp", bounded(clientIp, 64, "unknown"),
                        "userAgent", bounded(userAgent, 128, "unknown")))
                .retentionCategory("SECURITY_AUDIT")
                .chainPartitionKey("IAM_" + sha256(safeCorrelationId).substring(0, 32))
                .build();
        auditService.recordEvent(request, bounded(maskedPrincipal, 255, "anonymous"), "SYSTEM");
    }

    private String bounded(String value, int maxLength, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String safe = value.replaceAll("[\\p{Cntrl}]", " ").trim();
        return safe.length() <= maxLength ? safe : safe.substring(0, maxLength);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
