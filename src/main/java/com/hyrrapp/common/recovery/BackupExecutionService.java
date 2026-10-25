package com.hyrrapp.common.recovery;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class BackupExecutionService {

    private final RestoreGuardrails restoreGuardrails;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(SerializationFeature.INDENT_OUTPUT);

    /**
     * Initializes a new backup manifest.
     */
    public BackupManifest createBackupManifest(String environment, String gitCommit, String schemaVersion) {
        String backupId = "backup-" + Instant.now().toEpochMilli() + "-" + UUID.randomUUID().toString().substring(0, 8);
        return BackupManifest.builder()
                .backupId(backupId)
                .environment(environment != null ? environment : "production")
                .createdAt(Instant.now())
                .gitCommit(gitCommit != null ? gitCommit : "unknown")
                .schemaVersion(schemaVersion != null ? schemaVersion : "V74_1")
                .build();
    }

    /**
     * Inspects a generated file, computes its size and SHA-256 hash, and attaches it as a BackupArtifact.
     */
    public BackupArtifact registerArtifact(BackupManifest manifest, Path artifactFile,
                                          BackupComponentType component, BackupStrategy strategy,
                                          EncryptionStatus encryption) {
        if (!Files.exists(artifactFile)) {
            throw new IllegalArgumentException("Artifact file does not exist: " + artifactFile);
        }

        try {
            long sizeBytes = Files.size(artifactFile);
            String sha256 = restoreGuardrails.calculateSha256(artifactFile);

            BackupArtifact artifact = BackupArtifact.builder()
                    .fileName(artifactFile.getFileName().toString())
                    .component(component)
                    .strategy(strategy)
                    .sizeBytes(sizeBytes)
                    .sha256Checksum(sha256)
                    .encryption(encryption != null ? encryption : EncryptionStatus.UNENCRYPTED)
                    .createdAt(Instant.now())
                    .build();

            manifest.getArtifacts().add(artifact);
            log.info("Registered backup artifact [{}]: {} ({} bytes, sha256={})",
                    component, artifact.getFileName(), sizeBytes, sha256);
            return artifact;
        } catch (IOException e) {
            throw new RuntimeException("Failed registering backup artifact: " + artifactFile, e);
        }
    }

    /**
     * Serializes manifest to JSON, computes manifest SHA-256 hash, and writes manifest.json.
     */
    public Path finalizeManifest(BackupManifest manifest, Path destinationDir) throws IOException {
        Files.createDirectories(destinationDir);
        Path manifestPath = destinationDir.resolve("manifest.json");

        // Write preliminary JSON without manifest hash
        String preliminaryJson = objectMapper.writeValueAsString(manifest);
        String manifestSha256 = computeStringSha256(preliminaryJson);
        manifest.setManifestSha256(manifestSha256);

        // Write final JSON
        objectMapper.writeValue(manifestPath.toFile(), manifest);
        log.info("Finalized backup manifest for {}. Path: {}, Manifest SHA-256: {}",
                manifest.getBackupId(), manifestPath, manifestSha256);
        return manifestPath;
    }

    /**
     * Creates a ZIP archive of a document storage directory.
     */
    public Path archiveDocumentStorage(Path sourceDirectory, Path targetArchiveFile) throws IOException {
        if (!Files.exists(sourceDirectory)) {
            Files.createDirectories(sourceDirectory);
        }

        try (ZipOutputStream zos = new ZipOutputStream(Files.newOutputStream(targetArchiveFile))) {
            Files.walk(sourceDirectory)
                    .filter(path -> !Files.isDirectory(path))
                    .forEach(path -> {
                        String relativeName = sourceDirectory.relativize(path).toString().replace('\\', '/');
                        try {
                            ZipEntry zipEntry = new ZipEntry(relativeName);
                            zos.putNextEntry(zipEntry);
                            Files.copy(path, zos);
                            zos.closeEntry();
                        } catch (IOException e) {
                            throw new RuntimeException("Failed archiving document: " + path, e);
                        }
                    });
        }
        return targetArchiveFile;
    }

    /**
     * Validates and constructs a safe pg_dump execution command definition.
     * Enforces that port 5432 is strictly prohibited.
     */
    public String buildSafePgDumpCommand(String host, int port, String database, String outputFile, boolean isSchemaOnly) {
        if (port == RestoreGuardrails.PROTECTED_POSTGRES_PORT) {
            throw new RestoreSafetyException("CRITICAL SAFETY VIOLATION: Cannot execute backup targeting protected PostgreSQL port 5432!");
        }

        StringBuilder sb = new StringBuilder("pg_dump");
        sb.append(" -h ").append(host);
        sb.append(" -p ").append(port);
        sb.append(" -U ${DB_USERNAME}");
        sb.append(" -d ").append(database);
        sb.append(" -F c -b -v");
        if (isSchemaOnly) {
            sb.append(" --schema-only");
        }
        sb.append(" -f ").append(outputFile);
        return sb.toString();
    }

    private String computeStringSha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
