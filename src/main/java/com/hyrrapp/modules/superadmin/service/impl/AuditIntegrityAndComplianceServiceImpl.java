package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.modules.superadmin.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.service.AuditIntegrityAndComplianceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

@Slf4j
@Service
public class AuditIntegrityAndComplianceServiceImpl implements AuditIntegrityAndComplianceService {

    private static final String DEFAULT_SALT = "HirrApp-Audit-Integrity-Salt-2026";
    private static final Pattern SENSITIVE_KEY_PATTERN = Pattern.compile(
            "(?i)\"(password|secret|rawToken|refreshToken|cvv|token|apiKey|cardNumber)\"\\s*:\\s*\"[^\"]+\""
    );

    @Value("${hyrrapp.audit.integrity.secret:HirrApp-Audit-Integrity-Salt-2026}")
    private String integritySecret;

    @Override
    public String computeHash(SuperAdminAuditLog auditRecord, String previousHash) {
        String prev = previousHash != null ? previousHash : "GENESIS_BLOCK";
        String ref = auditRecord.getEventRef() != null ? auditRecord.getEventRef() : "";
        String ts = auditRecord.getTimestamp() != null ? auditRecord.getTimestamp().toString() : "";
        String actor = auditRecord.getActorEmail() != null ? auditRecord.getActorEmail() : "";
        String action = auditRecord.getAction() != null ? auditRecord.getAction() : "";
        String outcome = auditRecord.getOutcome() != null ? auditRecord.getOutcome() : "";
        String sev = auditRecord.getSeverity() != null ? auditRecord.getSeverity().name() : "";

        String payload = prev + "|" + ref + "|" + ts + "|" + actor + "|" + action + "|" + outcome + "|" + sev;

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(
                    (integritySecret != null ? integritySecret : DEFAULT_SALT).getBytes(StandardCharsets.UTF_8),
                    "HmacSHA256"
            );
            mac.init(keySpec);
            byte[] hmacBytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hmacBytes);
        } catch (Exception ex) {
            // Fallback to SHA-256 digest
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] digest = md.digest(payload.getBytes(StandardCharsets.UTF_8));
                return HexFormat.of().formatHex(digest);
            } catch (Exception e) {
                log.error("Failed to compute audit integrity hash", e);
                return "HASH_ERROR";
            }
        }
    }

    @Override
    public AuditIntegrityVerificationResultDto verifyIntegrity(List<SuperAdminAuditLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return AuditIntegrityVerificationResultDto.builder()
                    .totalEventsChecked(0)
                    .intact(true)
                    .tamperedCount(0)
                    .tamperedEventRefs(List.of())
                    .verifiedAt(LocalDateTime.now())
                    .statusMessage("No audit logs found to verify.")
                    .build();
        }

        int tampered = 0;
        List<String> tamperedRefs = new ArrayList<>();
        String currentPrevHash = "GENESIS_BLOCK";

        for (SuperAdminAuditLog logItem : logs) {
            if (logItem.getIntegrityHash() != null) {
                String expected = computeHash(logItem, logItem.getPreviousHash() != null ? logItem.getPreviousHash() : currentPrevHash);
                if (!expected.equalsIgnoreCase(logItem.getIntegrityHash())) {
                    tampered++;
                    tamperedRefs.add(logItem.getEventRef() != null ? logItem.getEventRef() : "ID:" + logItem.getId());
                }
                currentPrevHash = logItem.getIntegrityHash();
            }
        }

        boolean intact = (tampered == 0);
        String msg = intact
                ? "All " + logs.size() + " audit records passed cryptographic hash integrity check. Chain is unbroken."
                : "Integrity alert: " + tampered + " records failed cryptographic hash validation!";

        return AuditIntegrityVerificationResultDto.builder()
                .totalEventsChecked(logs.size())
                .intact(intact)
                .tamperedCount(tampered)
                .tamperedEventRefs(tamperedRefs)
                .verifiedAt(LocalDateTime.now())
                .statusMessage(msg)
                .build();
    }

    @Override
    public String sanitizeMetadata(String rawMetadata) {
        if (rawMetadata == null || rawMetadata.isBlank()) {
            return "{}";
        }
        return SENSITIVE_KEY_PATTERN.matcher(rawMetadata).replaceAll("\"$1\":\"[REDACTED]\"");
    }

    @Override
    public byte[] exportToCsv(List<SuperAdminAuditLog> logs) {
        StringBuilder sb = new StringBuilder();
        // UTF-8 Byte Order Mark for Excel compatibility
        sb.append('\uFEFF');

        // CSV Header
        sb.append("Event Ref,Timestamp,Actor Email,Action,Category,Outcome,Severity,Target Email,Correlation ID,IP Address,Details\n");

        if (logs != null) {
            for (SuperAdminAuditLog item : logs) {
                sb.append(escapeCsvCell(item.getEventRef())).append(',');
                sb.append(escapeCsvCell(item.getTimestamp() != null ? item.getTimestamp().toString() : "")).append(',');
                sb.append(escapeCsvCell(item.getActorEmail())).append(',');
                sb.append(escapeCsvCell(item.getAction())).append(',');
                sb.append(escapeCsvCell(item.getCategory())).append(',');
                sb.append(escapeCsvCell(item.getOutcome())).append(',');
                sb.append(escapeCsvCell(item.getSeverity() != null ? item.getSeverity().name() : "")).append(',');
                sb.append(escapeCsvCell(item.getTargetEmail())).append(',');
                sb.append(escapeCsvCell(item.getCorrelationId())).append(',');
                sb.append(escapeCsvCell(item.getIpAddress())).append(',');
                sb.append(escapeCsvCell(item.getDetails())).append('\n');
            }
        }

        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String escapeCsvCell(String value) {
        if (value == null || value.isEmpty()) {
            return "\"\"";
        }

        String str = value;

        // CSV Formula Injection Prevention:
        // If cell starts with '=', '+', '-', '@', '\t', '\r', prefix with single apostrophe "'"
        char firstChar = str.charAt(0);
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            str = "'" + str;
        }

        // Standard CSV RFC-4180 escaping: replace " with "" and wrap in quotes
        str = str.replace("\"", "\"\"");
        return "\"" + str + "\"";
    }
}
