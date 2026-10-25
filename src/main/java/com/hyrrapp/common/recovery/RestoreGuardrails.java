package com.hyrrapp.common.recovery;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Strict safety guardrails for backup and restoration procedures.
 * Enforces non-negotiable architectural invariants including refusal of port 5432.
 */
@Slf4j
@Component
public class RestoreGuardrails {

    public static final int PROTECTED_POSTGRES_PORT = 5432;

    /**
     * Verifies that the restore target is safe, isolated, and strictly NOT on port 5432.
     *
     * @param host Database host
     * @param port Database port
     * @param databaseName Database name
     * @param isIsolatedExplicitFlag Confirmation flag that target is an isolated sandbox
     */
    public void validateRestoreTarget(String host, int port, String databaseName, boolean isIsolatedExplicitFlag) {
        if (port == PROTECTED_POSTGRES_PORT) {
            log.error("CRITICAL SAFETY VIOLATION: Refusing restore targeting PostgreSQL port 5432 on host '{}'", host);
            throw new RestoreSafetyException("CRITICAL SAFETY VIOLATION: Refusing restoration operation targeting protected PostgreSQL port 5432!");
        }

        if (host == null || host.isBlank()) {
            throw new RestoreSafetyException("Restore target host cannot be null or empty.");
        }

        if (databaseName == null || databaseName.isBlank()) {
            throw new RestoreSafetyException("Restore target database name cannot be null or empty.");
        }

        if (!isIsolatedExplicitFlag) {
            throw new RestoreSafetyException("Restoration requires explicit confirmation that target '" + host + ":" + port + "/" + databaseName + "' is an isolated disposable environment.");
        }

        log.info("Restore target validated successfully: {}:{}/{}", host, port, databaseName);
    }

    /**
     * Validates cryptographic SHA-256 hash of a backup artifact before restore.
     */
    public void validateArtifactIntegrity(Path artifactPath, String expectedSha256) {
        if (artifactPath == null || !Files.exists(artifactPath)) {
            throw new RestoreSafetyException("Artifact file does not exist: " + artifactPath);
        }

        if (expectedSha256 == null || expectedSha256.isBlank()) {
            throw new RestoreSafetyException("Expected SHA-256 checksum is missing for artifact: " + artifactPath);
        }

        String calculatedSha256 = calculateSha256(artifactPath);
        if (!calculatedSha256.equalsIgnoreCase(expectedSha256.trim())) {
            log.error("Checksum mismatch for {}. Expected: {}, Calculated: {}", artifactPath, expectedSha256, calculatedSha256);
            throw new RestoreSafetyException("Artifact integrity check failed for '" + artifactPath.getFileName() + "'. Checksum mismatch.");
        }

        log.info("Artifact integrity verified: {} (SHA-256: {})", artifactPath.getFileName(), calculatedSha256);
    }

    /**
     * Validates encryption key presence when restoring encrypted artifacts.
     */
    public void validateEncryption(BackupArtifact artifact, String decryptionKey) {
        if (artifact == null) {
            throw new RestoreSafetyException("Artifact metadata cannot be null.");
        }

        if (artifact.getEncryption() != null && artifact.getEncryption() != EncryptionStatus.UNENCRYPTED) {
            if (decryptionKey == null || decryptionKey.isBlank()) {
                throw new RestoreSafetyException("Decryption key required for encrypted artifact: " + artifact.getFileName() + " (" + artifact.getEncryption() + ")");
            }
        }
    }

    /**
     * Validates that destination directory paths are safe and prevent directory traversal or root overwrites.
     */
    public void validateDestinationPath(Path path) {
        if (path == null) {
            throw new RestoreSafetyException("Destination path cannot be null.");
        }

        Path normalized = path.normalize().toAbsolutePath();
        if (normalized.getRoot() != null && normalized.equals(normalized.getRoot())) {
            throw new RestoreSafetyException("Refusing restore operation to filesystem root: " + path);
        }

        String pathString = path.toString();
        if (pathString.contains("..")) {
            throw new RestoreSafetyException("Path traversal prohibited in restore destination: " + path);
        }
    }

    public String calculateSha256(Path file) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream is = Files.newInputStream(file)) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = is.read(buffer)) != -1) {
                    digest.update(buffer, 0, read);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new RestoreSafetyException("Failed calculating SHA-256 checksum for: " + file, e);
        }
    }
}
