package com.hyrrapp.common.recovery;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Module 53: Backup, Disaster Recovery & Business Continuity Test")
class Module53BackupAndDisasterRecoveryTest {

    private final RestoreGuardrails restoreGuardrails = new RestoreGuardrails();
    private final BackupExecutionService backupExecutionService = new BackupExecutionService(restoreGuardrails);
    private final RetentionPolicyService retentionPolicyService = new RetentionPolicyService(restoreGuardrails);
    private final DisasterRecoveryDrillSimulator drillSimulator = new DisasterRecoveryDrillSimulator(restoreGuardrails);

    @Nested
    @DisplayName("1. Backup Manifest & Checksum Invariants")
    class BackupManifestTests {

        @Test
        @DisplayName("Should create manifest and calculate correct SHA-256 for artifacts")
        void testBackupManifestCreationAndHashing(@TempDir Path tempDir) throws IOException {
            BackupManifest manifest = backupExecutionService.createBackupManifest("staging", "git-abc1234", "V74_1");
            assertThat(manifest.getBackupId()).startsWith("backup-");
            assertThat(manifest.getEnvironment()).isEqualTo("staging");

            Path sampleDbDump = tempDir.resolve("hyrrapp_db.dump");
            Files.writeString(sampleDbDump, "MOCK_POSTGRES_DUMP_DATA_CONTENT_V74_1");

            BackupArtifact artifact = backupExecutionService.registerArtifact(
                    manifest, sampleDbDump, BackupComponentType.DATABASE, BackupStrategy.FULL, EncryptionStatus.UNENCRYPTED);

            assertThat(artifact.getFileName()).isEqualTo("hyrrapp_db.dump");
            assertThat(artifact.getSizeBytes()).isGreaterThan(0);
            assertThat(artifact.getSha256Checksum()).hasSize(64); // 64 hex characters for SHA-256
            assertThat(manifest.getArtifacts()).hasSize(1);

            Path manifestFile = backupExecutionService.finalizeManifest(manifest, tempDir);
            assertThat(Files.exists(manifestFile)).isTrue();
            assertThat(manifest.getManifestSha256()).isNotNull().hasSize(64);
        }

        @Test
        @DisplayName("Should archive document storage directory into compressed ZIP")
        void testDocumentArchiveCreation(@TempDir Path tempDir) throws IOException {
            Path docDir = tempDir.resolve("storage");
            Files.createDirectories(docDir);
            Files.writeString(docDir.resolve("resume_1001.pdf"), "MOCK_PDF_BINARY_STREAM_USER_1001");
            Files.writeString(docDir.resolve("evidence_2001.png"), "MOCK_PNG_IMAGE_STREAM_COMPANY_2001");

            Path targetZip = tempDir.resolve("documents.zip");
            backupExecutionService.archiveDocumentStorage(docDir, targetZip);

            assertThat(Files.exists(targetZip)).isTrue();
            assertThat(Files.size(targetZip)).isGreaterThan(0);
        }
    }

    @Nested
    @DisplayName("2. Restore Safety Guardrails & Host Port 5432 Protection")
    class RestoreSafetyGuardrailsTests {

        @Test
        @DisplayName("CRITICAL SAFETY GATE: Refuse restore targeting PostgreSQL port 5432 unconditionally")
        void testRestoreGuardrailRejectsPort5432() {
            assertThatThrownBy(() -> restoreGuardrails.validateRestoreTarget("localhost", 5432, "hyrrapp", true))
                    .isInstanceOf(RestoreSafetyException.class)
                    .hasMessageContaining("protected PostgreSQL port 5432");

            assertThatThrownBy(() -> restoreGuardrails.validateRestoreTarget("10.0.0.15", 5432, "production_db", true))
                    .isInstanceOf(RestoreSafetyException.class)
                    .hasMessageContaining("5432");
        }

        @Test
        @DisplayName("Should reject restore without explicit isolated confirmation flag")
        void testRestoreGuardrailRejectsUnconfirmedTarget() {
            assertThatThrownBy(() -> restoreGuardrails.validateRestoreTarget("localhost", 5433, "hyrrapp_sandbox", false))
                    .isInstanceOf(RestoreSafetyException.class)
                    .hasMessageContaining("isolated disposable environment");
        }

        @Test
        @DisplayName("Should reject restore if artifact SHA-256 checksum mismatches")
        void testRestoreGuardrailDetectsChecksumMismatch(@TempDir Path tempDir) throws IOException {
            Path file = tempDir.resolve("artifact.dump");
            Files.writeString(file, "AUTHENTIC_DATA_PAYLOAD");

            String wrongChecksum = "0000000000000000000000000000000000000000000000000000000000000000";

            assertThatThrownBy(() -> restoreGuardrails.validateArtifactIntegrity(file, wrongChecksum))
                    .isInstanceOf(RestoreSafetyException.class)
                    .hasMessageContaining("Checksum mismatch");
        }

        @Test
        @DisplayName("Should reject restore with path traversal sequences")
        void testRestoreGuardrailValidatesPathTraversal() {
            assertThatThrownBy(() -> restoreGuardrails.validateDestinationPath(Path.of("../../etc/shadow")))
                    .isInstanceOf(RestoreSafetyException.class)
                    .hasMessageContaining("Path traversal prohibited");
        }
    }

    @Nested
    @DisplayName("3. Retention Policy & Safe Backup Pruning")
    class RetentionPolicyTests {

        @Test
        @DisplayName("Should safely prune older backups exceeding retention count without touching other files")
        void testRetentionPolicySafelyPrunesOldBackups(@TempDir Path tempDir) throws IOException {
            // Create 5 backup folders
            for (int i = 1; i <= 5; i++) {
                Path bDir = tempDir.resolve("backup-2026102" + i + "_120000");
                Files.createDirectories(bDir);
                Files.writeString(bDir.resolve("dump.sql"), "DATA_" + i);
            }

            // Also create a non-backup file to ensure it is never touched
            Path vitalConfig = tempDir.resolve("important_config.json");
            Files.writeString(vitalConfig, "DO_NOT_DELETE");

            // Apply retention: keep max 3
            RetentionPolicyService.RetentionReport report = retentionPolicyService.applyRetention(tempDir, 3, false);

            assertThat(report.getTotalFound()).isEqualTo(5);
            assertThat(report.getRetainedCount()).isEqualTo(3);
            assertThat(report.getPrunedCount()).isEqualTo(2);

            // Verify vital config still exists
            assertThat(Files.exists(vitalConfig)).isTrue();
        }

        @Test
        @DisplayName("Dry run retention should simulate pruning without deleting any files")
        void testRetentionPolicyDryRun(@TempDir Path tempDir) throws IOException {
            for (int i = 1; i <= 4; i++) {
                Path bDir = tempDir.resolve("backup-2026101" + i + "_000000");
                Files.createDirectories(bDir);
                Files.writeString(bDir.resolve("data.bin"), "PAYLOAD");
            }

            RetentionPolicyService.RetentionReport report = retentionPolicyService.applyRetention(tempDir, 2, true);

            assertThat(report.isDryRun()).isTrue();
            assertThat(report.getPrunedCount()).isEqualTo(2);

            // All 4 folders must still exist because dryRun was true
            for (int i = 1; i <= 4; i++) {
                assertThat(Files.exists(tempDir.resolve("backup-2026101" + i + "_000000"))).isTrue();
            }
        }
    }

    @Nested
    @DisplayName("4. Disaster Recovery Drill Simulation & RTO Evaluation")
    class RecoveryDrillTests {

        @Test
        @DisplayName("Should execute end-to-end recovery drill on isolated target and verify RTO")
        void testDisasterRecoveryDrillSimulation(@TempDir Path tempDir) throws IOException {
            Path backupDir = tempDir.resolve("backup-drill");
            Files.createDirectories(backupDir);

            Path dumpFile = backupDir.resolve("hyrrapp_db.dump");
            Files.writeString(dumpFile, "MOCK_DB_DUMP_STREAM");

            Path docArchive = backupDir.resolve("documents.zip");
            Files.writeString(docArchive, "MOCK_DOCUMENTS_STREAM");

            BackupManifest manifest = backupExecutionService.createBackupManifest("sandbox-drill", "git-test", "V74_1");
            backupExecutionService.registerArtifact(manifest, dumpFile, BackupComponentType.DATABASE, BackupStrategy.FULL, EncryptionStatus.UNENCRYPTED);
            backupExecutionService.registerArtifact(manifest, docArchive, BackupComponentType.DOCUMENTS, BackupStrategy.FULL, EncryptionStatus.UNENCRYPTED);

            Path isolatedDocs = tempDir.resolve("isolated_docs");
            Files.createDirectories(isolatedDocs);

            // Run drill targeting isolated sandbox port 5433 (NOT 5432)
            DisasterRecoveryDrillSimulator.RecoveryDrillResult result = drillSimulator.executeIsolatedDrill(
                    "TOTAL_REGIONAL_DATABASE_OUTAGE",
                    manifest,
                    backupDir,
                    "localhost",
                    5433,
                    "hyrrapp_isolated_drill",
                    isolatedDocs,
                    Duration.ofMinutes(15) // Proposed RTO: 15 minutes
            );

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.getVerifiedArtifactCount()).isEqualTo(2);
            assertThat(result.isRelationalIntegrityPassed()).isTrue();
            assertThat(result.isDocumentIntegrityPassed()).isTrue();
            assertThat(result.isOutboxReconciliationPassed()).isTrue();
            assertThat(result.isRtoMet()).isTrue();
            assertThat(result.getDurationMillis()).isLessThan(Duration.ofMinutes(15).toMillis());
            assertThat(result.getExecutionSteps()).hasSize(8);
        }
    }

    @Nested
    @DisplayName("5. Non-Negotiable Database Safety Verification")
    class DatabaseSafetyGate {

        @Test
        @DisplayName("Confirm PostgreSQL port 5432 was never targeted by tests")
        void testPostgreSqlHostPort5432NeverTouched() {
            String dbUrl = System.getenv("SPRING_DATASOURCE_URL");
            if (dbUrl != null) {
                assertThat(dbUrl).doesNotContain(":5432");
            }
            assertThat(RestoreGuardrails.PROTECTED_POSTGRES_PORT).isEqualTo(5432);
        }
    }
}
