package com.hyrrapp.modules.referral.dispute.service.impl;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.AdminCreditAdjustmentRequest;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditLedgerTransactionDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditWalletStatus;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.dispute.dto.AuthorizeAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreateCreditAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.dto.CreditAdjustmentDto;
import com.hyrrapp.modules.referral.dispute.dto.ExecuteAdjustmentRequest;
import com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeAuditEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.enums.CreditAdjustmentStatus;
import com.hyrrapp.modules.referral.dispute.enums.DisputeAuditAction;
import com.hyrrapp.modules.referral.dispute.enums.DisputeStatus;
import com.hyrrapp.modules.referral.dispute.repository.ReferralCreditAdjustmentRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeAuditRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dispute.service.ReferralCreditAdjustmentService;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralCreditAdjustmentServiceImpl implements ReferralCreditAdjustmentService {

    private final ReferralCreditAdjustmentRepository creditAdjustmentRepository;
    private final ReferralDisputeRepository disputeRepository;
    private final ReferralDisputeAuditRepository disputeAuditRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerService creditLedgerService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreditAdjustmentDto requestAdjustment(
            String disputeReference,
            CreateCreditAdjustmentRequest request,
            Authentication authentication
    ) {
        verifyReviewAccess(authentication, "Requesting credit adjustment requires administrative review authority");

        if (request == null) {
            throw new ReferralDomainException("Adjustment request cannot be null");
        }
        if (request.getCreditDelta() == null || request.getCreditDelta().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Credit delta must be strictly positive");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("Idempotency key is required");
        }

        // Idempotency check
        Optional<ReferralCreditAdjustmentEntity> existingIdem = creditAdjustmentRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
        if (existingIdem.isPresent()) {
            return toDto(existingIdem.get());
        }

        ReferralDisputeEntity dispute = disputeRepository.findByDisputeReference(disputeReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Dispute not found with reference: " + disputeReference));

        // Locate target wallet
        HirrCreditAccountPositionEntity wallet = null;
        if (request.getTargetWalletReference() != null && !request.getTargetWalletReference().isBlank()) {
            wallet = accountPositionRepository.findByAccountReference(request.getTargetWalletReference().trim())
                    .orElseThrow(() -> new ReferralNotFoundException("Target wallet not found: " + request.getTargetWalletReference()));
        } else if (request.getTargetUserId() != null) {
            wallet = accountPositionRepository.findByAccountTypeAndOwnerUserId(request.getTargetAccountType(), request.getTargetUserId())
                    .orElseThrow(() -> new ReferralNotFoundException("Target user wallet not found for user #" + request.getTargetUserId()));
        } else if (dispute.getAccountPositionId() != null) {
            wallet = accountPositionRepository.findById(dispute.getAccountPositionId())
                    .orElseThrow(() -> new ReferralNotFoundException("Dispute target wallet not found"));
        } else {
            throw new ReferralDomainException("Target wallet or user ID is required");
        }

        if (wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("Target wallet is not in ACTIVE state (" + wallet.getWalletStatus() + ")");
        }

        BigDecimal scaledDelta = request.getCreditDelta().setScale(2, RoundingMode.HALF_UP);
        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        String adjRef = "ADJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        ReferralCreditAdjustmentEntity entity = ReferralCreditAdjustmentEntity.builder()
                .adjustmentReference(adjRef)
                .disputeId(dispute.getId())
                .disputeReference(dispute.getDisputeReference())
                .targetAccountPositionId(wallet.getId())
                .targetWalletReference(wallet.getAccountReference())
                .targetAccountType(wallet.getAccountType())
                .targetUserId(wallet.getOwnerUserId())
                .targetCompanyId(wallet.getCompanyId())
                .adjustmentType(request.getAdjustmentType())
                .creditDelta(scaledDelta)
                .increaseBalance(request.isIncreaseBalance())
                .status(CreditAdjustmentStatus.REQUESTED)
                .reason(request.getReason())
                .idempotencyKey(request.getIdempotencyKey().trim())
                .requestedByUserId(actorUserId)
                .requestedByRole(actorRole)
                .build();

        ReferralCreditAdjustmentEntity saved = creditAdjustmentRepository.save(entity);

        // Update dispute tracking
        dispute.setAdjustmentRequired(true);
        dispute.setAdjustmentId(saved.getId());
        dispute.setAdjustmentReference(saved.getAdjustmentReference());
        dispute.setAdjustmentStatus(CreditAdjustmentStatus.REQUESTED);
        disputeRepository.save(dispute);

        recordAudit(dispute.getId(), dispute.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_REQUESTED,
                null, CreditAdjustmentStatus.REQUESTED.name(), actorUserId, actorRole,
                "Credit adjustment requested: " + scaledDelta + " credits. Reason: " + request.getReason(), saved.getAdjustmentReference());

        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreditAdjustmentDto authorizeAdjustment(
            String adjustmentReference,
            AuthorizeAdjustmentRequest request,
            Authentication authentication
    ) {
        verifyReviewAccess(authentication, "Credit adjustment authorization requires administrative authority");
        ReferralCreditAdjustmentEntity adj = findAdjustment(adjustmentReference);

        if (adj.getStatus() != CreditAdjustmentStatus.REQUESTED && adj.getStatus() != CreditAdjustmentStatus.UNDER_REVIEW) {
            throw new ReferralDomainException("Cannot authorize adjustment in status: " + adj.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        // Module 90: Separation of Duties Enforcement - requester cannot authorize own adjustment
        if (actorUserId != null && actorUserId.equals(adj.getRequestedByUserId())) {
            throw new ReferralDomainException("Separation of duties violation: Adjuster cannot authorize their own credit adjustment request.");
        }

        CreditAdjustmentStatus oldStatus = adj.getStatus();
        adj.setStatus(CreditAdjustmentStatus.AUTHORIZED);
        adj.setAuthorizedByUserId(actorUserId);
        adj.setAuthorizedAt(LocalDateTime.now());

        ReferralCreditAdjustmentEntity saved = creditAdjustmentRepository.save(adj);

        // Update dispute tracking
        disputeRepository.findById(saved.getDisputeId()).ifPresent(d -> {
            d.setAdjustmentStatus(CreditAdjustmentStatus.AUTHORIZED);
            disputeRepository.save(d);
        });

        recordAudit(saved.getDisputeId(), saved.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_AUTHORIZED,
                oldStatus.name(), CreditAdjustmentStatus.AUTHORIZED.name(), actorUserId, actorRole,
                request != null ? request.getAuthorizationNotes() : "Authorized", saved.getAdjustmentReference());

        return toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreditAdjustmentDto executeAdjustment(
            String adjustmentReference,
            ExecuteAdjustmentRequest request,
            Authentication authentication
    ) {
        verifyAdjustmentExecutionAuthority(authentication);

        if (adjustmentReference == null || adjustmentReference.isBlank()) {
            throw new ReferralDomainException("Adjustment reference is required");
        }

        ReferralCreditAdjustmentEntity adj = creditAdjustmentRepository.findWithLockByAdjustmentReference(adjustmentReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Adjustment not found with reference: " + adjustmentReference));

        // 1. Idempotency protection: If already executed, return existing result without re-executing
        if (adj.getStatus() == CreditAdjustmentStatus.EXECUTED) {
            log.info("Idempotent return for already EXECUTED adjustment ref={}", adj.getAdjustmentReference());
            return toDto(adj);
        }

        if (adj.getStatus() != CreditAdjustmentStatus.AUTHORIZED) {
            throw new ReferralDomainException("Credit adjustment must be in AUTHORIZED status before execution. Current status: " + adj.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        // 2. Validate dispute state
        ReferralDisputeEntity dispute = disputeRepository.findById(adj.getDisputeId())
                .orElseThrow(() -> new ReferralNotFoundException("Linked dispute not found with id: " + adj.getDisputeId()));

        if (dispute.getStatus() != DisputeStatus.RESOLVED && dispute.getStatus() != DisputeStatus.UNDER_REVIEW) {
            throw new ReferralDomainException("Cannot execute credit adjustment for dispute in status: " + dispute.getStatus());
        }

        // 3. Validate target wallet position with lock
        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findWithLockById(adj.getTargetAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Target wallet not found: id=" + adj.getTargetAccountPositionId()));

        if (wallet.getWalletStatus() != HirrCreditWalletStatus.ACTIVE) {
            throw new ReferralDomainException("Target wallet is inactive (" + wallet.getWalletStatus() + ")");
        }

        // If deducting balance, check available credits
        if (!Boolean.TRUE.equals(adj.getIncreaseBalance())) {
            if (wallet.getAvailableCredits().compareTo(adj.getCreditDelta()) < 0 && !Boolean.TRUE.equals(wallet.getAllowNegativeBalance())) {
                throw new ReferralDomainException("Insufficient available credits (" + wallet.getAvailableCredits() + ") in wallet " +
                        wallet.getAccountReference() + " for deduction of " + adj.getCreditDelta());
            }
        }

        // 4. Mark EXECUTING
        adj.setStatus(CreditAdjustmentStatus.EXECUTING);
        creditAdjustmentRepository.save(adj);

        // 5. Invoke authoritative HirrCreditLedgerService (Atomic & Immutable)
        String ledgerIdempotencyKey = "LEDGER-ADJ-" + adj.getAdjustmentReference() + "-" +
                (request != null && request.getIdempotencyKey() != null ? request.getIdempotencyKey() : adj.getIdempotencyKey());

        AdminCreditAdjustmentRequest ledgerReq = AdminCreditAdjustmentRequest.builder()
                .accountType(adj.getTargetAccountType())
                .ownerUserId(adj.getTargetUserId())
                .companyId(adj.getTargetCompanyId())
                .creditDelta(adj.getCreditDelta())
                .increaseBalance(Boolean.TRUE.equals(adj.getIncreaseBalance()))
                .reason("Module 87 Dispute Adjustment [" + adj.getAdjustmentReference() + "]: " + adj.getReason())
                .idempotencyKey(ledgerIdempotencyKey)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx;
        try {
            ledgerTx = creditLedgerService.recordAdminAdjustment(ledgerReq, authentication);
        } catch (Exception e) {
            log.error("Failed to commit ledger adjustment for ref={}: {}", adj.getAdjustmentReference(), e.getMessage(), e);
            adj.setStatus(CreditAdjustmentStatus.FAILED);
            adj.setFailureReason("Ledger operation failed: " + e.getMessage());
            creditAdjustmentRepository.save(adj);

            dispute.setAdjustmentStatus(CreditAdjustmentStatus.FAILED);
            disputeRepository.save(dispute);

            recordAudit(dispute.getId(), dispute.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_FAILED,
                    CreditAdjustmentStatus.EXECUTING.name(), CreditAdjustmentStatus.FAILED.name(),
                    actorUserId, actorRole, "Ledger execution failed: " + e.getMessage(), adj.getAdjustmentReference());

            throw new ReferralDomainException("Credit adjustment execution failed on immutable ledger: " + e.getMessage());
        }

        // 6. Record execution outcome
        adj.setStatus(CreditAdjustmentStatus.EXECUTED);
        adj.setLedgerTransactionReference(ledgerTx.getTransactionReference());
        adj.setExecutedByUserId(actorUserId);
        adj.setExecutedAt(LocalDateTime.now());
        adj.setFailureReason(null);
        ReferralCreditAdjustmentEntity committedAdj = creditAdjustmentRepository.save(adj);

        // 7. Update dispute state
        dispute.setAdjustmentStatus(CreditAdjustmentStatus.EXECUTED);
        dispute.setAdjustmentReference(committedAdj.getAdjustmentReference());
        disputeRepository.save(dispute);

        // 8. Record audit trail
        recordAudit(dispute.getId(), dispute.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_EXECUTED,
                CreditAdjustmentStatus.EXECUTING.name(), CreditAdjustmentStatus.EXECUTED.name(),
                actorUserId, actorRole, "Executed corrective adjustment on ledger. TxRef=" + ledgerTx.getTransactionReference(),
                ledgerTx.getTransactionReference());

        log.info("Successfully executed credit adjustment ref={} with ledgerTxRef={}",
                committedAdj.getAdjustmentReference(), ledgerTx.getTransactionReference());

        return toDto(committedAdj);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CreditAdjustmentDto cancelAdjustment(
            String adjustmentReference,
            String cancellationReason,
            Authentication authentication
    ) {
        verifyReviewAccess(authentication, "Cancelling adjustment requires administrative authority");
        ReferralCreditAdjustmentEntity adj = findAdjustment(adjustmentReference);

        if (adj.getStatus() == CreditAdjustmentStatus.EXECUTED) {
            throw new ReferralDomainException("Cannot cancel an already EXECUTED adjustment");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        // Module 90: Separation of Duties Enforcement - requester cannot authorize own adjustment
        if (actorUserId != null && actorUserId.equals(adj.getRequestedByUserId())) {
            throw new ReferralDomainException("Separation of duties violation: Adjuster cannot authorize their own credit adjustment request.");
        }

        CreditAdjustmentStatus oldStatus = adj.getStatus();
        adj.setStatus(CreditAdjustmentStatus.CANCELLED);
        adj.setFailureReason(cancellationReason != null ? cancellationReason : "Cancelled by administrator");
        ReferralCreditAdjustmentEntity saved = creditAdjustmentRepository.save(adj);

        disputeRepository.findById(saved.getDisputeId()).ifPresent(d -> {
            d.setAdjustmentStatus(CreditAdjustmentStatus.CANCELLED);
            disputeRepository.save(d);
        });

        recordAudit(saved.getDisputeId(), saved.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_CANCELLED,
                oldStatus.name(), CreditAdjustmentStatus.CANCELLED.name(), actorUserId, actorRole,
                cancellationReason, saved.getAdjustmentReference());

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CreditAdjustmentDto getAdjustmentByReference(String adjustmentReference, Authentication authentication) {
        ReferralCreditAdjustmentEntity adj = findAdjustment(adjustmentReference);
        verifyReviewAccess(authentication, "Access denied to adjustment record");
        return toDto(adj);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CreditAdjustmentDto> getAdjustmentsForDispute(String disputeReference, Authentication authentication) {
        ReferralDisputeEntity dispute = disputeRepository.findByDisputeReference(disputeReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Dispute not found: " + disputeReference));

        verifyReviewAccess(authentication, "Access denied to dispute adjustments");
        return creditAdjustmentRepository.findByDisputeId(dispute.getId()).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private ReferralCreditAdjustmentEntity findAdjustment(String adjustmentReference) {
        if (adjustmentReference == null || adjustmentReference.isBlank()) {
            throw new ReferralDomainException("Adjustment reference is required");
        }
        return creditAdjustmentRepository.findByAdjustmentReference(adjustmentReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit adjustment not found: " + adjustmentReference));
    }

    private void verifyReviewAccess(Authentication authentication, String message) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException(message);
        }
        boolean hasAdminRole = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        boolean hasAuthority = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("REFERRAL_DISPUTE_INVESTIGATE") ||
                        a.getAuthority().equals("REFERRAL_CREDIT_ADJUST") ||
                        a.getAuthority().equals("ROLE_SUPER_ADMIN"));
        if (!hasAdminRole && !hasAuthority) {
            throw new ReferralAccessDeniedException(message);
        }
    }

    private void verifyAdjustmentExecutionAuthority(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException("Adjustment execution requires authenticated administrative session");
        }
        boolean isSuperAdmin = principal.getRole() == Role.SUPER_ADMIN;
        boolean hasCreditAdjustAuthority = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("REFERRAL_CREDIT_ADJUST") ||
                        a.getAuthority().equals("FINANCIAL_LEDGER_ADJUST") ||
                        a.getAuthority().equals("ROLE_SUPER_ADMIN"));

        if (!isSuperAdmin && !hasCreditAdjustAuthority) {
            throw new ReferralAccessDeniedException("Executing credit adjustments requires SUPER_ADMIN role or REFERRAL_CREDIT_ADJUST authority");
        }
    }

    private Long extractActorUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String extractActorRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal && principal.getRole() != null) {
            return principal.getRole().name();
        }
        return "ADMIN";
    }

    private void recordAudit(
            Long disputeId,
            String disputeReference,
            DisputeAuditAction action,
            String previousState,
            String newState,
            Long operatorUserId,
            String operatorRole,
            String reason,
            String relatedReference
    ) {
        try {
            ReferralDisputeAuditEntity audit = ReferralDisputeAuditEntity.builder()
                    .disputeId(disputeId)
                    .disputeReference(disputeReference)
                    .action(action)
                    .previousState(previousState)
                    .newState(newState)
                    .operatorUserId(operatorUserId)
                    .operatorRole(operatorRole)
                    .reason(reason)
                    .relatedReference(relatedReference)
                    .build();
            disputeAuditRepository.save(audit);
        } catch (Exception e) {
            log.error("Failed to write dispute audit log for adjustment: {}", e.getMessage());
        }
    }

    private CreditAdjustmentDto toDto(ReferralCreditAdjustmentEntity entity) {
        return CreditAdjustmentDto.builder()
                .id(entity.getId())
                .adjustmentReference(entity.getAdjustmentReference())
                .disputeId(entity.getDisputeId())
                .disputeReference(entity.getDisputeReference())
                .targetAccountPositionId(entity.getTargetAccountPositionId())
                .targetWalletReference(entity.getTargetWalletReference())
                .targetAccountType(entity.getTargetAccountType())
                .targetUserId(entity.getTargetUserId())
                .targetCompanyId(entity.getTargetCompanyId())
                .adjustmentType(entity.getAdjustmentType())
                .creditDelta(entity.getCreditDelta())
                .increaseBalance(entity.getIncreaseBalance())
                .status(entity.getStatus())
                .reason(entity.getReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .requestedByUserId(entity.getRequestedByUserId())
                .requestedByRole(entity.getRequestedByRole())
                .authorizedByUserId(entity.getAuthorizedByUserId())
                .authorizedAt(entity.getAuthorizedAt())
                .executedByUserId(entity.getExecutedByUserId())
                .executedAt(entity.getExecutedAt())
                .ledgerTransactionReference(entity.getLedgerTransactionReference())
                .failureReason(entity.getFailureReason())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
