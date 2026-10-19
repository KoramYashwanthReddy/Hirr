package com.hyrrapp.modules.billing.audit;

import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationRequest;
import com.hyrrapp.modules.billing.audit.dto.AuditIntegrityVerificationResultDto;
import com.hyrrapp.modules.billing.entity.BillingAuditLogEntity;
import com.hyrrapp.modules.billing.repository.BillingAuditLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
public class AuditIntegrityServiceImpl implements AuditIntegrityService {

    private final BillingAuditLogRepository auditLogRepository;
    private final AuditIntegrityRunRepository integrityRunRepository;

    public AuditIntegrityServiceImpl(BillingAuditLogRepository auditLogRepository, AuditIntegrityRunRepository integrityRunRepository) {
        this.auditLogRepository = auditLogRepository;
        this.integrityRunRepository = integrityRunRepository;
    }

    private static final String GENESIS_HASH = "0000000000000000000000000000000000000000000000000000000000000000";

    @Override
    public synchronized void stampIntegrity(BillingAuditLogEntity entity) {
        String partition = entity.getChainPartitionKey() != null ? entity.getChainPartitionKey() : "GLOBAL";
        entity.setChainPartitionKey(partition);

        Optional<BillingAuditLogEntity> latestOpt = auditLogRepository
                .findFirstByChainPartitionKeyOrderByChainSequenceDesc(partition);

        long nextSeq = latestOpt.map(l -> l.getChainSequence() + 1).orElse(1L);
        String prevHash = latestOpt.map(BillingAuditLogEntity::getIntegrityHash).orElse(GENESIS_HASH);

        entity.setChainSequence(nextSeq);
        entity.setPreviousRecordHash(prevHash);
        entity.setIntegrityHash(computeRecordHash(entity, prevHash));
    }

    @Override
    @Transactional
    public AuditIntegrityVerificationResultDto verifyIntegrity(AuditIntegrityVerificationRequest request, Authentication auth) {
        String partition = (request != null && request.getPartitionKey() != null) ? request.getPartitionKey() : "GLOBAL";
        long maxRecords = (request != null && request.getMaxRecords() != null && request.getMaxRecords() > 0) ? request.getMaxRecords() : 500L;
        String actor = (auth != null) ? auth.getName() : "SUPER_ADMIN";

        String runId = "RUN-" + UUID.randomUUID().toString();
        LocalDateTime startedAt = LocalDateTime.now();

        Optional<BillingAuditLogEntity> latestOpt = auditLogRepository
                .findFirstByChainPartitionKeyOrderByChainSequenceDesc(partition);

        if (latestOpt.isEmpty()) {
            AuditIntegrityRunEntity emptyRun = AuditIntegrityRunEntity.builder()
                    .runId(runId)
                    .partitionKey(partition)
                    .startSequence(0L)
                    .endSequence(0L)
                    .recordsChecked(0L)
                    .status(AuditIntegrityStatus.VERIFIED)
                    .mismatchDetails("Zero records present in partition " + partition)
                    .verifiedBy(actor)
                    .startedAt(startedAt)
                    .completedAt(LocalDateTime.now())
                    .build();
            integrityRunRepository.save(emptyRun);

            return mapToDto(emptyRun);
        }

        long maxSeq = latestOpt.get().getChainSequence();
        long startSeq = Math.max(1L, maxSeq - maxRecords + 1);

        List<BillingAuditLogEntity> records = auditLogRepository
                .findByChainPartitionKeyAndChainSequenceBetweenOrderByChainSequenceAsc(partition, startSeq, maxSeq);

        AuditIntegrityStatus status = AuditIntegrityStatus.VERIFIED;
        String mismatchedEventId = null;
        String mismatchDetails = null;

        String expectedPrevHash = (startSeq == 1L) ? GENESIS_HASH : null;

        for (int i = 0; i < records.size(); i++) {
            BillingAuditLogEntity rec = records.get(i);

            // If we don't know the exact previous hash at the boundary, initialize from the first record's stored previous
            if (expectedPrevHash == null) {
                expectedPrevHash = rec.getPreviousRecordHash();
            }

            // Verify chain link
            if (!expectedPrevHash.equalsIgnoreCase(rec.getPreviousRecordHash())) {
                status = AuditIntegrityStatus.TAMPER_DETECTED;
                mismatchedEventId = rec.getEventId();
                mismatchDetails = String.format("Chain break at sequence %d: stored previous hash %s does not match expected %s",
                        rec.getChainSequence(), rec.getPreviousRecordHash(), expectedPrevHash);
                log.error("AUDIT INTEGRITY VIOLATION: {}", mismatchDetails);
                break;
            }

            // Verify record hash
            String calculatedHash = computeRecordHash(rec, rec.getPreviousRecordHash());
            if (!calculatedHash.equalsIgnoreCase(rec.getIntegrityHash())) {
                status = AuditIntegrityStatus.TAMPER_DETECTED;
                mismatchedEventId = rec.getEventId();
                mismatchDetails = String.format("Payload tampering at sequence %d (eventId: %s): stored hash %s does not match calculated %s",
                        rec.getChainSequence(), rec.getEventId(), rec.getIntegrityHash(), calculatedHash);
                log.error("AUDIT INTEGRITY VIOLATION: {}", mismatchDetails);
                break;
            }

            expectedPrevHash = rec.getIntegrityHash();
        }

        AuditIntegrityRunEntity run = AuditIntegrityRunEntity.builder()
                .runId(runId)
                .partitionKey(partition)
                .startSequence(startSeq)
                .endSequence(maxSeq)
                .recordsChecked((long) records.size())
                .status(status)
                .mismatchedEventId(mismatchedEventId)
                .mismatchDetails(mismatchDetails != null ? mismatchDetails : "All " + records.size() + " records successfully verified")
                .verifiedBy(actor)
                .startedAt(startedAt)
                .completedAt(LocalDateTime.now())
                .build();

        integrityRunRepository.save(run);

        return mapToDto(run);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditIntegrityVerificationResultDto verifyRecordIntegrity(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            throw new IllegalArgumentException("Event ID cannot be null or blank");
        }

        Optional<BillingAuditLogEntity> recordOpt = auditLogRepository.findByEventId(eventId);
        if (recordOpt.isEmpty()) {
            return AuditIntegrityVerificationResultDto.builder()
                    .runId("RECORD-CHECK-" + UUID.randomUUID())
                    .recordsChecked(0L)
                    .status(AuditIntegrityStatus.TAMPER_DETECTED)
                    .mismatchedEventId(eventId)
                    .mismatchDetails("Record not found for event ID: " + eventId)
                    .startedAt(LocalDateTime.now())
                    .completedAt(LocalDateTime.now())
                    .build();
        }

        BillingAuditLogEntity rec = recordOpt.get();
        String calculatedHash = computeRecordHash(rec, rec.getPreviousRecordHash());
        boolean hashMatches = calculatedHash.equalsIgnoreCase(rec.getIntegrityHash());

        boolean chainMatches = true;
        String chainMismatchDetails = null;

        if (rec.getChainSequence() != null && rec.getChainSequence() == 1L) {
            chainMatches = GENESIS_HASH.equalsIgnoreCase(rec.getPreviousRecordHash());
            if (!chainMatches) {
                chainMismatchDetails = "Genesis record does not link to genesis hash";
            }
        }

        AuditIntegrityStatus status = (hashMatches && chainMatches) ? AuditIntegrityStatus.VERIFIED : AuditIntegrityStatus.TAMPER_DETECTED;
        String details = (status == AuditIntegrityStatus.VERIFIED)
                ? "Record cryptographic integrity verified successfully"
                : (!hashMatches ? "Payload tampering detected: calculated hash " + calculatedHash + " does not match stored " + rec.getIntegrityHash() : chainMismatchDetails);

        return AuditIntegrityVerificationResultDto.builder()
                .runId("RECORD-CHECK-" + UUID.randomUUID())
                .partitionKey(rec.getChainPartitionKey())
                .startSequence(rec.getChainSequence())
                .endSequence(rec.getChainSequence())
                .recordsChecked(1L)
                .status(status)
                .mismatchedEventId(status == AuditIntegrityStatus.TAMPER_DETECTED ? rec.getEventId() : null)
                .mismatchDetails(details)
                .startedAt(LocalDateTime.now())
                .completedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AuditIntegrityRunEntity> getVerificationRunByRunId(String runId) {
        return integrityRunRepository.findByRunId(runId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AuditIntegrityRunEntity> getRecentVerificationRuns() {
        return integrityRunRepository.findTop20ByOrderByStartedAtDesc();
    }

    @Override
    public String computeRecordHash(BillingAuditLogEntity entity, String previousHash) {
        String canonical = String.format("%s|%d|%s|%s|%s|%s|%s|%s|%s",
                entity.getChainPartitionKey() != null ? entity.getChainPartitionKey() : "GLOBAL",
                entity.getChainSequence() != null ? entity.getChainSequence() : 1L,
                entity.getEventId() != null ? entity.getEventId() : "",
                entity.getActorEmail() != null ? entity.getActorEmail().trim() : "",
                entity.getAction() != null ? entity.getAction().trim() : "",
                entity.getTargetEntity() != null ? entity.getTargetEntity().trim() : "",
                entity.getTargetEntityId() != null ? entity.getTargetEntityId().trim() : "",
                entity.getOutcome() != null ? entity.getOutcome().trim() : "SUCCESS",
                previousHash != null ? previousHash : GENESIS_HASH
        );

        return sha256Hex(canonical);
    }

    private String sha256Hex(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    private AuditIntegrityVerificationResultDto mapToDto(AuditIntegrityRunEntity run) {
        return AuditIntegrityVerificationResultDto.builder()
                .runId(run.getRunId())
                .partitionKey(run.getPartitionKey())
                .startSequence(run.getStartSequence())
                .endSequence(run.getEndSequence())
                .recordsChecked(run.getRecordsChecked())
                .status(run.getStatus())
                .mismatchedEventId(run.getMismatchedEventId())
                .mismatchDetails(run.getMismatchDetails())
                .verifiedBy(run.getVerifiedBy())
                .startedAt(run.getStartedAt())
                .completedAt(run.getCompletedAt())
                .build();
    }
}
