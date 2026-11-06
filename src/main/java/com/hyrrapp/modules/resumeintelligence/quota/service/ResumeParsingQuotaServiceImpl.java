package com.hyrrapp.modules.resumeintelligence.quota.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionEntity;
import com.hyrrapp.modules.billing.entity.SubscriptionPlanEntity;
import com.hyrrapp.modules.billing.quota.QuotaExceededException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionPlanRepository;
import com.hyrrapp.modules.billing.repository.SubscriptionRepository;
import com.hyrrapp.modules.resumeintelligence.quota.dto.*;
import com.hyrrapp.modules.resumeintelligence.quota.entity.*;
import com.hyrrapp.modules.resumeintelligence.quota.enums.*;
import com.hyrrapp.modules.resumeintelligence.quota.repository.*;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeParsingQuotaServiceImpl implements ResumeParsingQuotaService {

    private final UserRepository userRepository;
    private final UserDocumentRepository userDocumentRepository;
    private final ResumeVersionRepository resumeVersionRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionPlanRepository planRepository;
    private final BillingAccountRepository billingAccountRepository;

    private final ResumeParsingQuotaLedgerRepository ledgerRepository;
    private final ResumeParsingUsageOperationRepository operationRepository;
    private final ResumeParsingQuotaAuditEventRepository auditEventRepository;

    @Override
    @Transactional(readOnly = true)
    public ResumeParsingEntitlementDto getEntitlement(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.getId()));

        LocalDateTime now = LocalDateTime.now();
        ResumeParsingQuotaLedgerEntity ledger = resolveOrCreateCurrentLedger(user, now);

        boolean hasQuota = ledger.hasAvailableQuota();
        String restrictionReason = null;
        if (!hasQuota) {
            restrictionReason = "Monthly resume parsing quota (" + ledger.getAllocatedQuota() + ") exhausted. Remaining: 0";
        }

        return ResumeParsingEntitlementDto.builder()
                .userId(user.getId())
                .billingAccountId(ledger.getBillingAccount() != null ? ledger.getBillingAccount().getId() : null)
                .subscriptionId(ledger.getSubscription() != null ? ledger.getSubscription().getId() : null)
                .planCode(ledger.getPlanCode())
                .planName(resolvePlanName(ledger.getPlanCode()))
                .subscriptionStatus(ledger.getSubscription() != null ? ledger.getSubscription().getStatus().name() : "FREE_TIER")
                .parsingAllowed(hasQuota)
                .unlimited(ledger.isUnlimited())
                .allocatedQuota(ledger.getAllocatedQuota())
                .consumedCount(ledger.getConsumedCount())
                .reservedCount(ledger.getReservedCount())
                .remainingQuota(ledger.getAvailableQuota())
                .periodStart(ledger.getPeriodStart())
                .periodEnd(ledger.getPeriodEnd())
                .nextResetDate(ledger.getPeriodEnd())
                .restrictionReason(restrictionReason)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeParsingUsageSummaryDto getUsageSummary(UserPrincipal principal) {
        if (principal == null) throw new BadRequestException("User principal is required");
        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.getId()));

        LocalDateTime now = LocalDateTime.now();
        ResumeParsingQuotaLedgerEntity ledger = resolveOrCreateCurrentLedger(user, now);

        long lifetimeParsed = operationRepository.countByUserIdAndStatus(user.getId(), ParsingQuotaStatus.CONSUMED);
        long lifetimeReleased = operationRepository.countByUserIdAndStatus(user.getId(), ParsingQuotaStatus.RELEASED);

        int totalUsed = ledger.getConsumedCount() + ledger.getReservedCount();
        double usagePct = ledger.isUnlimited() ? 0.0 :
                (ledger.getAllocatedQuota() > 0 ? ((double) totalUsed / ledger.getAllocatedQuota()) * 100.0 : 100.0);

        return ResumeParsingUsageSummaryDto.builder()
                .userId(user.getId())
                .planCode(ledger.getPlanCode())
                .planName(resolvePlanName(ledger.getPlanCode()))
                .totalAllocatedQuota(ledger.getAllocatedQuota())
                .totalConsumed(ledger.getConsumedCount())
                .totalReserved(ledger.getReservedCount())
                .remainingQuota(ledger.getAvailableQuota())
                .usagePercentage(Math.min(100.0, Math.round(usagePct * 10.0) / 10.0))
                .lifetimeParsedCount(lifetimeParsed)
                .successfulParsesCount(lifetimeParsed)
                .failedParsesCount(lifetimeReleased)
                .currentPeriodStart(ledger.getPeriodStart())
                .currentPeriodEnd(ledger.getPeriodEnd())
                .nextResetDate(ledger.getPeriodEnd())
                .quotaExhausted(!ledger.hasAvailableQuota())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ResumeParsingUsageOperationDto> getUsageHistory(UserPrincipal principal, Pageable pageable) {
        if (principal == null) throw new BadRequestException("User principal is required");
        return operationRepository.findByUserIdOrderByCreatedAtDesc(principal.getId(), pageable)
                .map(this::mapOperationToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeParsingUsageOperationDto getUsageOperationById(UserPrincipal principal, Long usageId) {
        if (principal == null) throw new BadRequestException("User principal is required");
        ResumeParsingUsageOperationEntity op = operationRepository.findById(usageId)
                .orElseThrow(() -> new ResourceNotFoundException("Usage operation not found: " + usageId));

        if (!op.getUser().getId().equals(principal.getId())) {
            throw new BadRequestException("Access denied to usage operation");
        }
        return mapOperationToDto(op);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReserveQuotaResponse reserveQuota(UserPrincipal principal, ReserveQuotaRequest request) {
        if (principal == null) throw new BadRequestException("User principal is required");
        if (request == null || request.getDocumentId() == null) {
            throw new BadRequestException("Document ID is required to reserve quota");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.getId()));

        UserDocument doc = userDocumentRepository.findById(request.getDocumentId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + request.getDocumentId()));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new BadRequestException("Access denied: You do not own document " + request.getDocumentId());
        }

        ResumeVersion version = null;
        if (request.getResumeVersionId() != null) {
            version = resumeVersionRepository.findById(request.getResumeVersionId()).orElse(null);
        }

        // Idempotency check: "parse_doc_{docId}_ver_{versionNumber}"
        String versionRef = version != null ? String.valueOf(version.getVersionNumber()) : "1";
        String idempotencyKey = request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()
                ? request.getIdempotencyKey().trim()
                : "parse_doc_" + doc.getId() + "_ver_" + versionRef;

        Optional<ResumeParsingUsageOperationEntity> existingOp = operationRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOp.isPresent()) {
            ResumeParsingUsageOperationEntity op = existingOp.get();
            if (op.getStatus() == ParsingQuotaStatus.RESERVED || op.getStatus() == ParsingQuotaStatus.CONSUMED) {
                log.info("Idempotent hit for parse quota reservation key {}. Returning existing reservation.", idempotencyKey);
                return ReserveQuotaResponse.builder()
                        .reserved(true)
                        .operationId(op.getId())
                        .idempotencyKey(op.getIdempotencyKey())
                        .status(op.getStatus())
                        .remainingQuota(op.getLedger().getAvailableQuota())
                        .message("Idempotent reservation reused")
                        .build();
            }
        }

        LocalDateTime now = LocalDateTime.now();
        // Concurrency-safe lock on the user's active quota ledger
        ResumeParsingQuotaLedgerEntity ledger = ledgerRepository.findCurrentLedgerForUserForUpdate(user.getId(), now)
                .orElseGet(() -> resolveOrCreateCurrentLedger(user, now));

        if (!ledger.hasAvailableQuota()) {
            log.warn("Resume parsing quota exceeded for user {}. Allocated: {}, Consumed: {}, Reserved: {}",
                    user.getId(), ledger.getAllocatedQuota(), ledger.getConsumedCount(), ledger.getReservedCount());
            throw new QuotaExceededException(
                    "resume_parses",
                    java.math.BigDecimal.valueOf(ledger.getConsumedCount() + ledger.getReservedCount()),
                    java.math.BigDecimal.valueOf(ledger.getAllocatedQuota()),
                    java.math.BigDecimal.valueOf(request.getQuantity() != null && request.getQuantity() > 0 ? request.getQuantity() : 1)
            );
        }

        // Increment reserved count atomically
        ledger.setReservedCount(ledger.getReservedCount() + 1);
        ledger = ledgerRepository.save(ledger);

        ResumeParsingUsageOperationEntity operation = ResumeParsingUsageOperationEntity.builder()
                .ledger(ledger)
                .user(user)
                .document(doc)
                .resumeVersion(version)
                .jobKey(request.getJobKey())
                .idempotencyKey(idempotencyKey)
                .status(ParsingQuotaStatus.RESERVED)
                .quantity(1)
                .operationType(request.getOperationType() != null ? request.getOperationType() : ParsingOperationType.STANDARD_PARSE)
                .reason("Parsing initiated for document " + doc.getId())
                .reservedAt(now)
                .build();

        operation = operationRepository.save(operation);

        recordAudit(user, user, ParsingQuotaAuditAction.QUOTA_RESERVED, operation,
                "Reserved 1 parsing quota unit for document " + doc.getId() + " (Remaining: " + ledger.getAvailableQuota() + ")");

        log.info("Successfully reserved resume parsing quota for user {} document {}. Remaining quota: {}",
                user.getId(), doc.getId(), ledger.getAvailableQuota());

        return ReserveQuotaResponse.builder()
                .reserved(true)
                .operationId(operation.getId())
                .idempotencyKey(operation.getIdempotencyKey())
                .status(operation.getStatus())
                .remainingQuota(ledger.getAvailableQuota())
                .message("Resume parsing quota reserved successfully")
                .expiresAt(now.plusHours(2))
                .build();
    }

    @Override
    @Transactional
    public void commitReservation(String jobKey) {
        if (jobKey == null || jobKey.isBlank()) return;

        Optional<ResumeParsingUsageOperationEntity> opOpt = operationRepository.findByJobKey(jobKey);
        if (opOpt.isEmpty()) {
            log.warn("No parsing quota operation found to commit for job key: {}", jobKey);
            return;
        }

        ResumeParsingUsageOperationEntity op = opOpt.get();
        if (op.getStatus() != ParsingQuotaStatus.RESERVED) {
            log.info("Operation {} already in status {}. Skipping commit.", op.getId(), op.getStatus());
            return;
        }

        ResumeParsingQuotaLedgerEntity ledger = op.getLedger();
        ledger.setReservedCount(Math.max(0, ledger.getReservedCount() - 1));
        ledger.setConsumedCount(ledger.getConsumedCount() + 1);
        ledgerRepository.save(ledger);

        op.setStatus(ParsingQuotaStatus.CONSUMED);
        op.setSettledAt(LocalDateTime.now());
        operationRepository.save(op);

        recordAudit(op.getUser(), op.getUser(), ParsingQuotaAuditAction.QUOTA_CONSUMED, op,
                "Committed 1 parsing quota unit on successful job completion: " + jobKey);

        log.info("Committed parsing quota reservation for jobKey: {}", jobKey);
    }

    @Override
    @Transactional
    public void releaseReservation(String jobKey, String reason) {
        if (jobKey == null || jobKey.isBlank()) return;

        Optional<ResumeParsingUsageOperationEntity> opOpt = operationRepository.findByJobKey(jobKey);
        if (opOpt.isEmpty()) {
            log.warn("No parsing quota operation found to release for job key: {}", jobKey);
            return;
        }

        ResumeParsingUsageOperationEntity op = opOpt.get();
        if (op.getStatus() != ParsingQuotaStatus.RESERVED) {
            log.info("Operation {} is in status {}. Cannot release non-reserved operation.", op.getId(), op.getStatus());
            return;
        }

        ResumeParsingQuotaLedgerEntity ledger = op.getLedger();
        ledger.setReservedCount(Math.max(0, ledger.getReservedCount() - 1));
        ledgerRepository.save(ledger);

        op.setStatus(ParsingQuotaStatus.RELEASED);
        op.setReason(reason != null ? reason : "Job cancelled or failed permanently");
        op.setSettledAt(LocalDateTime.now());
        operationRepository.save(op);

        recordAudit(op.getUser(), op.getUser(), ParsingQuotaAuditAction.QUOTA_RELEASED, op,
                "Released 1 parsing quota unit due to job failure/cancellation: " + op.getReason());

        log.info("Released parsing quota reservation for jobKey: {}. Reason: {}", jobKey, op.getReason());
    }

    @Override
    @Transactional
    public void handleSubscriptionChange(Long userId) {
        if (userId == null) return;
        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return;

        LocalDateTime now = LocalDateTime.now();
        Optional<ResumeParsingQuotaLedgerEntity> ledgerOpt = ledgerRepository.findCurrentLedgerForUser(userId, now);
        if (ledgerOpt.isPresent()) {
            ResumeParsingQuotaLedgerEntity ledger = ledgerOpt.get();
            resolvePlanAndLimits(user, ledger);
            ledgerRepository.save(ledger);
            recordAudit(user, user, ParsingQuotaAuditAction.QUOTA_RESET, null,
                    "Updated parsing quota ledger on subscription change. New plan: " + ledger.getPlanCode() + ", Quota: " + ledger.getAllocatedQuota());
        }
    }

    private synchronized ResumeParsingQuotaLedgerEntity resolveOrCreateCurrentLedger(User user, LocalDateTime now) {
        Optional<ResumeParsingQuotaLedgerEntity> existing = ledgerRepository.findCurrentLedgerForUser(user.getId(), now);
        if (existing.isPresent()) {
            return existing.get();
        }

        ResumeParsingQuotaLedgerEntity ledger = new ResumeParsingQuotaLedgerEntity();
        ledger.setUser(user);
        resolvePlanAndLimits(user, ledger);

        BillingAccountEntity billingAccount = billingAccountRepository.findByUserId(user.getId()).orElse(null);
        ledger.setBillingAccount(billingAccount);

        ledger.setConsumedCount(0);
        ledger.setReservedCount(0);
        ledger.setActive(true);

        try {
            ledger = ledgerRepository.save(ledger);
            recordAudit(user, user, ParsingQuotaAuditAction.QUOTA_ALLOCATED, null,
                    "Allocated " + (ledger.isUnlimited() ? "unlimited" : ledger.getAllocatedQuota()) +
                            " resume parsing units for period " + ledger.getPeriodStart() + " to " + ledger.getPeriodEnd());
            return ledger;
        } catch (Exception e) {
            // Concurrent insert race condition fallback
            return ledgerRepository.findCurrentLedgerForUser(user.getId(), now)
                    .orElseThrow(() -> new IllegalStateException("Failed to resolve or create quota ledger for user " + user.getId()));
        }
    }

    private void resolvePlanAndLimits(User user, ResumeParsingQuotaLedgerEntity ledger) {
        List<SubscriptionEntity> subs = subscriptionRepository.findActiveSubscriptionsByUserId(user.getId());
        if (!subs.isEmpty()) {
            SubscriptionEntity activeSub = subs.get(0);
            ledger.setSubscription(activeSub);

            Optional<SubscriptionPlanEntity> planOpt = planRepository.findById(activeSub.getPlanId());
            String planCode = planOpt.map(SubscriptionPlanEntity::getCode).orElse("CANDIDATE_FREE");
            ledger.setPlanCode(planCode);

            // Period resolution
            if (activeSub.getCurrentPeriodStart() != null && activeSub.getCurrentPeriodEnd() != null) {
                ledger.setPeriodStart(activeSub.getCurrentPeriodStart());
                ledger.setPeriodEnd(activeSub.getCurrentPeriodEnd());
            } else {
                LocalDateTime start = LocalDateTime.now().with(TemporalAdjusters.firstDayOfMonth()).withHour(0).withMinute(0).withSecond(0).withNano(0);
                LocalDateTime end = start.plusMonths(1);
                ledger.setPeriodStart(start);
                ledger.setPeriodEnd(end);
            }

            // Quota derivation
            String codeLower = planCode.toLowerCase();
            if (codeLower.contains("enterprise")) {
                ledger.setAllocatedQuota(-1); // Unlimited
            } else if (codeLower.contains("pro") || codeLower.contains("growth") || codeLower.contains("premium")) {
                ledger.setAllocatedQuota(50);
            } else if (codeLower.contains("starter") || codeLower.contains("basic")) {
                ledger.setAllocatedQuota(10);
            } else {
                ledger.setAllocatedQuota(5);
            }
        } else {
            // Free candidate tier default
            ledger.setSubscription(null);
            ledger.setPlanCode("FREE");
            LocalDateTime start = LocalDateTime.now().with(TemporalAdjusters.firstDayOfMonth()).withHour(0).withMinute(0).withSecond(0).withNano(0);
            LocalDateTime end = start.plusMonths(1);
            ledger.setPeriodStart(start);
            ledger.setPeriodEnd(end);
            ledger.setAllocatedQuota(1); // 1 free parse per month
        }
    }

    private String resolvePlanName(String planCode) {
        if (planCode == null) return "Free Tier";
        String lower = planCode.toLowerCase();
        if (lower.contains("enterprise")) return "Enterprise Plan";
        if (lower.contains("pro")) return "Professional Candidate Plan";
        if (lower.contains("premium")) return "Premium Candidate Plan";
        if (lower.contains("starter")) return "Starter Plan";
        return "Free Candidate Tier";
    }

    private void recordAudit(User user, User actor, ParsingQuotaAuditAction action,
                             ResumeParsingUsageOperationEntity op, String details) {
        try {
            ResumeParsingQuotaAuditEventEntity audit = ResumeParsingQuotaAuditEventEntity.builder()
                    .user(user)
                    .actor(actor)
                    .actionType(action)
                    .operation(op)
                    .details(details)
                    .build();
            auditEventRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to persist quota audit event: {}", e.getMessage());
        }
    }

    private ResumeParsingUsageOperationDto mapOperationToDto(ResumeParsingUsageOperationEntity e) {
        if (e == null) return null;
        return ResumeParsingUsageOperationDto.builder()
                .id(e.getId())
                .ledgerId(e.getLedger() != null ? e.getLedger().getId() : null)
                .userId(e.getUser() != null ? e.getUser().getId() : null)
                .documentId(e.getDocument() != null ? e.getDocument().getId() : null)
                .resumeVersionId(e.getResumeVersion() != null ? e.getResumeVersion().getId() : null)
                .jobKey(e.getJobKey())
                .idempotencyKey(e.getIdempotencyKey())
                .status(e.getStatus())
                .quantity(e.getQuantity())
                .operationType(e.getOperationType())
                .reason(e.getReason())
                .reservedAt(e.getReservedAt())
                .settledAt(e.getSettledAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}
