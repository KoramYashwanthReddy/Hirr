package com.hyrrapp.modules.featureflag.service;

import com.hyrrapp.modules.featureflag.dto.AuditIntegrityReportResponse;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
public class AuditIntegrityService {

    public static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";
    public static final String ALGORITHM = "SHA-256";

    /**
     * Computes the canonical SHA-256 hash of an audit record given its fields and the previous hash.
     */
    public String calculateRecordHash(
            String eventId,
            Instant timestamp,
            String action,
            String resourceType,
            String resourceId,
            String featureKey,
            String actorEmail,
            String outcome,
            String beforeState,
            String afterState,
            String previousHash
    ) {
        String canonicalPayload = String.join("|",
                Objects.toString(eventId, ""),
                timestamp != null ? String.valueOf(timestamp.toEpochMilli()) : "",
                Objects.toString(action, ""),
                Objects.toString(resourceType, ""),
                Objects.toString(resourceId, ""),
                Objects.toString(featureKey, ""),
                Objects.toString(actorEmail, ""),
                Objects.toString(outcome, ""),
                computeSha256(beforeState != null ? beforeState : ""),
                computeSha256(afterState != null ? afterState : ""),
                Objects.toString(previousHash, GENESIS_HASH)
        );

        return computeSha256(canonicalPayload);
    }

    /**
     * Checks if a single audit record's stored hash matches its calculated hash.
     */
    public boolean verifyRecord(FeatureAuditLog log) {
        if (log == null || log.getRecordHash() == null) return false;

        String expectedHash = calculateRecordHash(
                log.getEventId(),
                log.getTimestamp(),
                log.getAction(),
                log.getResourceType() != null ? log.getResourceType().name() : null,
                log.getResourceId(),
                log.getFeatureKey(),
                log.getActorEmail(),
                log.getOutcome() != null ? log.getOutcome().name() : null,
                log.getBeforeState(),
                log.getAfterState(),
                log.getPreviousHash()
        );

        return MessageDigest.isEqual(
                log.getRecordHash().getBytes(StandardCharsets.UTF_8),
                expectedHash.getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * Verifies the cryptographic chain of sequential audit logs.
     */
    public AuditIntegrityReportResponse verifyChain(List<FeatureAuditLog> records) {
        Instant now = Instant.now();
        if (records == null || records.isEmpty()) {
            return AuditIntegrityReportResponse.builder()
                    .status("EMPTY")
                    .totalRecords(0)
                    .verifiedRecords(0)
                    .invalidRecords(0)
                    .details("No audit logs found to verify.")
                    .verifiedAt(now)
                    .verificationAlgorithm(ALGORITHM)
                    .issues(List.of())
                    .build();
        }

        List<String> issues = new ArrayList<>();
        long verifiedCount = 0;
        long invalidCount = 0;
        String brokenAtEventId = null;

        String expectedPrevHash = GENESIS_HASH;

        for (int i = 0; i < records.size(); i++) {
            FeatureAuditLog record = records.get(i);

            // 1. Check previous hash linkage
            if (i == 0) {
                // If it's the genesis record or first in slice, verify it has either GENESIS or its recorded previous hash
                if (record.getPreviousHash() == null) {
                    issues.add(String.format("Record id=%d (eventId=%s) is missing previousHash", record.getId(), record.getEventId()));
                    invalidCount++;
                    if (brokenAtEventId == null) brokenAtEventId = record.getEventId();
                } else {
                    expectedPrevHash = record.getPreviousHash();
                }
            } else {
                if (!Objects.equals(record.getPreviousHash(), expectedPrevHash)) {
                    issues.add(String.format("Record id=%d (eventId=%s) previousHash mismatch! Expected: %s, Found: %s",
                            record.getId(), record.getEventId(), expectedPrevHash, record.getPreviousHash()));
                    invalidCount++;
                    if (brokenAtEventId == null) brokenAtEventId = record.getEventId();
                }
            }

            // 2. Check record hash validity
            boolean isContentValid = verifyRecord(record);
            if (!isContentValid) {
                issues.add(String.format("Record id=%d (eventId=%s) content tampering detected! Stored hash does not match canonical payload.",
                        record.getId(), record.getEventId()));
                invalidCount++;
                if (brokenAtEventId == null) brokenAtEventId = record.getEventId();
            } else if (issues.isEmpty() || !issues.get(issues.size() - 1).contains(String.valueOf(record.getId()))) {
                verifiedCount++;
            }

            expectedPrevHash = record.getRecordHash();
        }

        String status = invalidCount == 0 ? "VERIFIED" : "TAMPER_DETECTED";
        String details = invalidCount == 0
                ? String.format("Successfully verified cryptographic SHA-256 hash chain across all %d audit records.", records.size())
                : String.format("Integrity verification failed! Detected %d invalid or tampered records in the chain.", invalidCount);

        return AuditIntegrityReportResponse.builder()
                .status(status)
                .totalRecords(records.size())
                .verifiedRecords(verifiedCount)
                .invalidRecords(invalidCount)
                .brokenChainAtEventId(brokenAtEventId)
                .details(details)
                .verifiedAt(now)
                .verificationAlgorithm(ALGORITHM)
                .issues(issues)
                .build();
    }

    private String computeSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance(ALGORITHM);
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }
}
