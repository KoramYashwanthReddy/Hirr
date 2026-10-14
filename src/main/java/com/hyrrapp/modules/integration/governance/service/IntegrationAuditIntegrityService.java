package com.hyrrapp.modules.integration.governance.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.governance.dto.IntegrityVerificationResultDto;
import com.hyrrapp.modules.integration.governance.entity.IntegrationGovernanceAuditLog;
import com.hyrrapp.modules.integration.governance.entity.IntegrationIntegrityVerificationRun;
import com.hyrrapp.modules.integration.governance.model.IntegrityVerificationStatus;
import com.hyrrapp.modules.integration.governance.repository.IntegrationGovernanceAuditLogRepository;
import com.hyrrapp.modules.integration.governance.repository.IntegrationIntegrityVerificationRunRepository;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class IntegrationAuditIntegrityService {

    private final IntegrationGovernanceAuditLogRepository auditLogRepository;
    private final IntegrationIntegrityVerificationRunRepository verificationRunRepository;
    private final IntegrationAuthorizationService authorizationService;

    @Transactional
    public IntegrityVerificationResultDto verifyChainIntegrity(
            UserPrincipal principal,
            Long companyId,
            IntegrationScope scope
    ) {
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        IntegrationScope targetScope = scope != null ? scope : IntegrationScope.PLATFORM;
        String actor = principal != null ? principal.getUsername() : "SYSTEM";

        List<IntegrationGovernanceAuditLog> records = targetCompanyId != null
                ? auditLogRepository.findByScopeAndCompanyIdOrderBySequenceNumberAsc(targetScope, targetCompanyId)
                : auditLogRepository.findByScopeAndCompanyIdIsNullOrderBySequenceNumberAsc(targetScope);

        if (records.isEmpty()) {
            IntegrationIntegrityVerificationRun run = IntegrationIntegrityVerificationRun.builder()
                    .companyId(targetCompanyId)
                    .scope(targetScope)
                    .totalRecordsChecked(0L)
                    .status(IntegrityVerificationStatus.NO_RECORDS)
                    .verifiedBy(actor)
                    .createdAt(LocalDateTime.now())
                    .build();
            verificationRunRepository.save(run);

            return IntegrityVerificationResultDto.builder()
                    .runId(run.getId())
                    .companyId(targetCompanyId)
                    .totalRecordsChecked(0L)
                    .status(IntegrityVerificationStatus.NO_RECORDS)
                    .verifiedBy(actor)
                    .verifiedAt(run.getCreatedAt())
                    .message("No audit records found in chain for verification scope")
                    .build();
        }

        long expectedSeq = 1L;
        String expectedPrevHash = IntegrationGovernanceAuditService.GENESIS_HASH;
        String lastHash = null;

        for (IntegrationGovernanceAuditLog rec : records) {
            // 1. Verify sequence continuity
            if (rec.getSequenceNumber() != expectedSeq) {
                String error = String.format("Sequence gap detected at record ID %d. Expected sequence %d but found %d",
                        rec.getId(), expectedSeq, rec.getSequenceNumber());
                return recordFailure(targetCompanyId, targetScope, records.size(), IntegrityVerificationStatus.BROKEN_CHAIN,
                        rec.getId(), rec.getSequenceNumber(), error, actor);
            }

            // 2. Verify previous hash pointer
            if (!expectedPrevHash.equalsIgnoreCase(rec.getPreviousHash())) {
                String error = String.format("Hash chain linkage broken at record ID %d (seq %d). Expected previous hash '%s' but found '%s'",
                        rec.getId(), rec.getSequenceNumber(), expectedPrevHash, rec.getPreviousHash());
                return recordFailure(targetCompanyId, targetScope, records.size(), IntegrityVerificationStatus.BROKEN_CHAIN,
                        rec.getId(), rec.getSequenceNumber(), error, actor);
            }

            // 3. Recalculate record hash and verify tamper resistance
            String computedHash = IntegrationGovernanceAuditService.calculateRecordHash(
                    rec.getSequenceNumber(),
                    rec.getPreviousHash(),
                    rec.getEventType() != null ? rec.getEventType().name() : "",
                    rec.getSeverity() != null ? rec.getSeverity().name() : "",
                    rec.getActorEmail() != null ? rec.getActorEmail() : "",
                    rec.getCompanyId() != null ? String.valueOf(rec.getCompanyId()) : "",
                    rec.getResourceType() != null ? rec.getResourceType() : "",
                    rec.getResourceId() != null ? rec.getResourceId() : "",
                    rec.getActionSummary(),
                    rec.getOutcome() != null ? rec.getOutcome().name() : "",
                    rec.getCreatedAt()
            );

            if (!computedHash.equalsIgnoreCase(rec.getRecordHash())) {
                String error = String.format("Cryptographic hash mismatch at record ID %d (seq %d). Stored hash '%s' does not match computed hash '%s'",
                        rec.getId(), rec.getSequenceNumber(), rec.getRecordHash(), computedHash);
                return recordFailure(targetCompanyId, targetScope, records.size(), IntegrityVerificationStatus.TAMPERED,
                        rec.getId(), rec.getSequenceNumber(), error, actor);
            }

            expectedPrevHash = rec.getRecordHash();
            lastHash = rec.getRecordHash();
            expectedSeq++;
        }

        // All records verified successfully
        IntegrationIntegrityVerificationRun run = IntegrationIntegrityVerificationRun.builder()
                .companyId(targetCompanyId)
                .scope(targetScope)
                .totalRecordsChecked((long) records.size())
                .status(IntegrityVerificationStatus.VERIFIED)
                .lastVerifiedHash(lastHash)
                .verifiedBy(actor)
                .createdAt(LocalDateTime.now())
                .build();
        verificationRunRepository.save(run);

        return IntegrityVerificationResultDto.builder()
                .runId(run.getId())
                .companyId(targetCompanyId)
                .totalRecordsChecked((long) records.size())
                .status(IntegrityVerificationStatus.VERIFIED)
                .lastVerifiedHash(lastHash)
                .verifiedBy(actor)
                .verifiedAt(run.getCreatedAt())
                .message(String.format("Cryptographic audit integrity verified: %d records in unbroken chain", records.size()))
                .build();
    }

    private IntegrityVerificationResultDto recordFailure(
            Long companyId,
            IntegrationScope scope,
            long checkedCount,
            IntegrityVerificationStatus status,
            Long recordId,
            Long sequenceNumber,
            String details,
            String actor
    ) {
        log.error("Audit integrity verification failed for company {}! Status: {}, Details: {}", companyId, status, details);
        IntegrationIntegrityVerificationRun run = IntegrationIntegrityVerificationRun.builder()
                .companyId(companyId)
                .scope(scope)
                .totalRecordsChecked(checkedCount)
                .status(status)
                .tamperedRecordId(recordId)
                .tamperedSequenceNumber(sequenceNumber)
                .brokenLinkDetails(details)
                .verifiedBy(actor)
                .createdAt(LocalDateTime.now())
                .build();
        verificationRunRepository.save(run);

        return IntegrityVerificationResultDto.builder()
                .runId(run.getId())
                .companyId(companyId)
                .totalRecordsChecked(checkedCount)
                .status(status)
                .tamperedRecordId(recordId)
                .tamperedSequenceNumber(sequenceNumber)
                .brokenLinkDetails(details)
                .verifiedBy(actor)
                .verifiedAt(run.getCreatedAt())
                .message(details)
                .build();
    }

    @Transactional(readOnly = true)
    public Page<IntegrationIntegrityVerificationRun> getVerificationHistory(
            UserPrincipal principal,
            Long companyId,
            Pageable pageable
    ) {
        boolean isSuperAdmin = isSuperAdmin(principal);
        Long targetCompanyId = resolveCompanyId(principal, companyId);
        return verificationRunRepository.findAccessibleRuns(isSuperAdmin, targetCompanyId, pageable);
    }

    private boolean isSuperAdmin(UserPrincipal principal) {
        return principal != null && principal.getAuthorities() != null &&
                principal.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN"));
    }

    private Long resolveCompanyId(UserPrincipal principal, Long requestedCompanyId) {
        if (isSuperAdmin(principal)) {
            return requestedCompanyId;
        }
        return principal != null && authorizationService != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
    }
}
