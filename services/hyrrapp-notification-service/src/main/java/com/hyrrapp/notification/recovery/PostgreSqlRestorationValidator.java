package com.hyrrapp.notification.recovery;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Module 38: Non-destructive PostgreSQL restoration validation safeguards.
 * Ensures target environment is isolated and backup artifacts are verified before any restore command runs.
 */
@Slf4j
@Component
public class PostgreSqlRestorationValidator {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RestorationValidationResult {
        private boolean valid;
        private String checksumCalculated;
        private String checksumExpected;
        private List<String> errorMessages;
        private List<String> warnings;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RestorationSafetyResult {
        private boolean safeToProceed;
        private String targetDescription;
        private boolean isolatedConfirmationProvided;
        private List<String> safetyViolations;
        private List<String> passedGuards;
    }

    /**
     * Validates backup manifest and computes SHA-256 of the dump data.
     */
    public RestorationValidationResult validateBackup(PostgreSqlBackupMetadata metadata, byte[] dumpBytes) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (metadata == null) {
            errors.add("Backup metadata manifest is missing or null");
            return RestorationValidationResult.builder()
                    .valid(false)
                    .errorMessages(errors)
                    .warnings(warnings)
                    .build();
        }

        if (metadata.getBackupId() == null || metadata.getBackupId().isBlank()) {
            errors.add("Backup ID is missing from manifest");
        }

        if (metadata.getSchemaVersion() == null || metadata.getSchemaVersion().isBlank()) {
            errors.add("Schema version is missing from manifest");
        }

        if (dumpBytes == null || dumpBytes.length == 0) {
            errors.add("Database dump file is empty (0 bytes) or null");
            return RestorationValidationResult.builder()
                    .valid(false)
                    .errorMessages(errors)
                    .warnings(warnings)
                    .build();
        }

        String calculatedChecksum = computeSha256(dumpBytes);
        String expectedChecksum = metadata.getChecksumSha256();

        if (expectedChecksum == null || expectedChecksum.isBlank()) {
            errors.add("Expected SHA-256 checksum is missing from manifest");
        } else if (!expectedChecksum.equalsIgnoreCase(calculatedChecksum)) {
            errors.add(String.format("Checksum mismatch! Manifest SHA-256 [%s] does not match calculated dump SHA-256 [%s]",
                    expectedChecksum, calculatedChecksum));
        }

        if (metadata.getTableCounts() == null || metadata.getTableCounts().isEmpty()) {
            warnings.add("Manifest does not contain table record count telemetry");
        }

        boolean valid = errors.isEmpty();
        if (valid) {
            log.info("Backup manifest and dump validated successfully [backupId={}, sizeBytes={}]",
                    metadata.getBackupId(), dumpBytes.length);
        } else {
            log.warn("Backup validation failed for backupId {}: {}", metadata.getBackupId(), errors);
        }

        return RestorationValidationResult.builder()
                .valid(valid)
                .checksumCalculated(calculatedChecksum)
                .checksumExpected(expectedChecksum)
                .errorMessages(errors)
                .warnings(warnings)
                .build();
    }

    /**
     * Evaluates whether restoring to the specified target host, port, and database name is safe.
     * Enforces the non-negotiable safety gate: target must be explicitly confirmed as an isolated environment.
     */
    public RestorationSafetyResult evaluateRestorationSafety(String targetHost, int targetPort, String targetDb, boolean isolatedConfirmation) {
        List<String> violations = new ArrayList<>();
        List<String> passed = new ArrayList<>();
        String targetDesc = String.format("%s:%d/%s", targetHost, targetPort, targetDb);

        if (targetHost == null || targetHost.isBlank()) {
            violations.add("Target database host must be specified");
        } else {
            passed.add("Target host specified: " + targetHost);
        }

        if (targetPort <= 0 || targetPort > 65535) {
            violations.add("Invalid target database port: " + targetPort);
        } else {
            passed.add("Target port valid: " + targetPort);
        }

        if (targetDb == null || targetDb.isBlank()) {
            violations.add("Target database name must be specified");
        } else {
            passed.add("Target database specified: " + targetDb);
        }

        if (!isolatedConfirmation) {
            violations.add("CRITICAL SAFETY GATE: Restoration requires explicit isolatedConfirmation confirming target is an isolated sandbox or recovery instance");
        } else {
            passed.add("SAFETY GATE PASSED: Explicit isolated sandbox confirmation provided by operator");
        }

        boolean safe = violations.isEmpty();
        if (!safe) {
            log.warn("Restoration safety check BLOCKED restore to target [{}]: {}", targetDesc, violations);
        } else {
            log.info("Restoration safety check APPROVED for isolated target [{}]", targetDesc);
        }

        return RestorationSafetyResult.builder()
                .safeToProceed(safe)
                .targetDescription(targetDesc)
                .isolatedConfirmationProvided(isolatedConfirmation)
                .safetyViolations(violations)
                .passedGuards(passed)
                .build();
    }

    private String computeSha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}

