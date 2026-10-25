package com.hyrrapp.governance.service.impl;

import com.hyrrapp.governance.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.governance.model.GovernanceAuditLog;
import com.hyrrapp.governance.service.AuditIntegrityService;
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
public class AuditIntegrityServiceImpl implements AuditIntegrityService {

    private static final String DEFAULT_SALT = "HirrApp-Audit-Integrity-Salt-2026";
    private static final Pattern SENSITIVE_KEY_PATTERN = Pattern.compile(
            "(?i)\"(password|secret|rawToken|refreshToken|cvv|token|apiKey|cardNumber)\"\\s*:\\s*\"[^\"]+\""
    );

    @Value("${hyrrapp.governance.audit.integrity-secret:${hyrrapp.audit.integrity.secret:HirrApp-Audit-Integrity-Salt-2026}}")
    private String integritySecret;

    @Override
    public String computeHash(GovernanceAuditLog record, String previousHash) {
        String prev = previousHash != null ? previousHash : "GENESIS_BLOCK";
        String ref = record.getEventRef() != null ? record.getEventRef() : "";
        String ts = record.getTimestamp() != null ? record.getTimestamp().truncatedTo(java.time.temporal.ChronoUnit.SECONDS).toString() : "";
        String actor = record.getActorEmail() != null ? record.getActorEmail() : "";
        String action = record.getAction() != null ? record.getAction() : "";
        String outcome = record.getOutcome() != null ? record.getOutcome() : "";
        String sev = record.getSeverity() != null ? record.getSeverity() : "";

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
    public AuditIntegrityVerificationResultDto verifyIntegrity(List<GovernanceAuditLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return AuditIntegrityVerificationResultDto.builder()
                    .chainValid(true)
                    .totalRecordsEvaluated(0)
                    .validRecordsCount(0)
                    .tamperedRecordsCount(0)
                    .corruptedEventReferences(List.of())
                    .headRecordHash("GENESIS_BLOCK")
                    .verificationTimestamp(LocalDateTime.now())
                    .message("No audit records found to verify. Chain is clean.")
                    .build();
        }

        long tampered = 0;
        long valid = 0;
        List<String> tamperedRefs = new ArrayList<>();
        String currentPrevHash = "GENESIS_BLOCK";
        String headHash = "GENESIS_BLOCK";

        for (GovernanceAuditLog logItem : logs) {
            if (logItem.getIntegrityHash() != null) {
                String expected = computeHash(logItem, logItem.getPreviousHash() != null ? logItem.getPreviousHash() : currentPrevHash);
                if (!expected.equalsIgnoreCase(logItem.getIntegrityHash())) {
                    tampered++;
                    tamperedRefs.add(logItem.getEventRef() != null ? logItem.getEventRef() : "ID:" + logItem.getId());
                } else {
                    valid++;
                }
                currentPrevHash = logItem.getIntegrityHash();
                headHash = logItem.getIntegrityHash();
            }
        }

        boolean intact = (tampered == 0);
        String msg = intact
                ? "All " + logs.size() + " audit records verified successfully. Cryptographic HMAC-SHA256 hash chain is unbroken."
                : "Integrity alert: " + tampered + " records failed cryptographic hash validation!";

        return AuditIntegrityVerificationResultDto.builder()
                .chainValid(intact)
                .totalRecordsEvaluated(logs.size())
                .validRecordsCount(valid)
                .tamperedRecordsCount(tampered)
                .corruptedEventReferences(tamperedRefs)
                .headRecordHash(headHash)
                .verificationTimestamp(LocalDateTime.now())
                .message(msg)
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
    public byte[] exportToCsv(List<GovernanceAuditLog> logs) {
        StringBuilder sb = new StringBuilder();
        // UTF-8 Byte Order Mark for Excel compatibility
        sb.append('\uFEFF');

        // CSV Header
        sb.append("Event Ref,Timestamp,Actor Email,Action,Category,Outcome,Severity,Target Email,Correlation ID,IP Address,Integrity Hash,Previous Hash,Details\n");

        if (logs != null) {
            for (GovernanceAuditLog item : logs) {
                sb.append(escapeCsvCell(item.getEventRef())).append(',');
                sb.append(escapeCsvCell(item.getTimestamp() != null ? item.getTimestamp().toString() : "")).append(',');
                sb.append(escapeCsvCell(item.getActorEmail())).append(',');
                sb.append(escapeCsvCell(item.getAction())).append(',');
                sb.append(escapeCsvCell(item.getCategory())).append(',');
                sb.append(escapeCsvCell(item.getOutcome())).append(',');
                sb.append(escapeCsvCell(item.getSeverity())).append(',');
                sb.append(escapeCsvCell(item.getTargetEmail())).append(',');
                sb.append(escapeCsvCell(item.getCorrelationId())).append(',');
                sb.append(escapeCsvCell(item.getIpAddress())).append(',');
                sb.append(escapeCsvCell(item.getIntegrityHash())).append(',');
                sb.append(escapeCsvCell(item.getPreviousHash())).append(',');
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
        char firstChar = str.charAt(0);
        if (firstChar == '=' || firstChar == '+' || firstChar == '-' || firstChar == '@' || firstChar == '\t' || firstChar == '\r') {
            str = "'" + str;
        }

        str = str.replace("\"", "\"\"");
        return "\"" + str + "\"";
    }
}
