package com.hyrrapp.modules.referral.escrow.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ErrorCode;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.LockedFinancialHierarchy;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.repository.CampaignBountyReservationRepository;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.entity.ReferralRewardEligibilityEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.escrow.dto.*;
import com.hyrrapp.modules.referral.escrow.entity.ReferralEscrowAuditLogEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralPendingPayableEntity;
import com.hyrrapp.modules.referral.escrow.entity.ReferralRewardEscrowAllocationEntity;
import com.hyrrapp.modules.referral.escrow.enums.EscrowAllocationStatus;
import com.hyrrapp.modules.referral.escrow.enums.PendingPayableStatus;
import com.hyrrapp.modules.referral.escrow.enums.RewardType;
import com.hyrrapp.modules.referral.escrow.repository.ReferralEscrowAuditLogRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralPendingPayableRepository;
import com.hyrrapp.modules.referral.escrow.repository.ReferralRewardEscrowAllocationRepository;
import com.hyrrapp.modules.referral.escrow.service.ReferralRewardEscrowService;
import com.hyrrapp.modules.referral.hiring.entity.ReferralHiringRewardEligibilityEntity;
import com.hyrrapp.modules.referral.hiring.model.HiringRewardEligibilityStatus;
import com.hyrrapp.modules.referral.hiring.repository.ReferralHiringRewardEligibilityRepository;
import com.hyrrapp.modules.referral.ledger.dto.JournalDto;
import com.hyrrapp.modules.referral.ledger.dto.PostRewardJournalRequest;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
import com.hyrrapp.modules.referral.model.RewardEligibilityStatus;
import com.hyrrapp.modules.referral.repository.ReferralRewardEligibilityRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.referral.tax.dto.ComplianceClearanceDto;
import com.hyrrapp.modules.referral.tax.service.ReferralTaxComplianceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralRewardEscrowServiceImpl implements ReferralRewardEscrowService {

    private final ReferralRewardEscrowAllocationRepository allocationRepository;
    private final ReferralPendingPayableRepository payableRepository;
    private final ReferralEscrowAuditLogRepository auditLogRepository;
    private final ReferralSubmissionRepository submissionRepository;
    private final ReferralHiringRewardEligibilityRepository hiringRewardEligibilityRepository;
    private final ReferralRewardEligibilityRepository generalRewardEligibilityRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private ReferralFinancialLockCoordinator lockCoordinator;

    @Autowired(required = false)
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @Autowired(required = false)
    private ReferralLedgerService ledgerService;

    @Autowired(required = false)
    private ReferralTaxComplianceService taxComplianceService;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralRewardEscrowAllocationDto allocateRewardEscrow(
            Long companyId,
            AllocateRewardEscrowRequest request,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        // 1. Idempotency Check by key
        String idempotencyKey = request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null;
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<ReferralRewardEscrowAllocationEntity> existing = allocationRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                ReferralRewardEscrowAllocationEntity entity = existing.get();
                if (!entity.getCompanyId().equals(companyId)) {
                    throw new AccessDeniedException("Cross-tenant idempotency access denied");
                }
                log.info("Idempotent escrow allocation replay for key [{}]", idempotencyKey);
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay(idempotencyKey, "Escrow allocation replay");
                }
                return toAllocationDto(entity);
            }
        }

        // 2. Validate Referral Submission
        ReferralSubmissionEntity submission = submissionRepository.findByIdAndCompanyId(request.getReferralSubmissionId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral submission not found for company: " + request.getReferralSubmissionId()));

        Long campaignId = submission.getCampaignId();
        Long beneficiaryUserId = submission.getReferrerUserId();

        // 3. Resolve Authoritative Reward Eligibility & Amount
        ResolvedRewardEligibility resolved = resolveRewardEligibility(companyId, submission, request);

        BigDecimal grossAmount = request.getAllocatedAmount() != null ? request.getAllocatedAmount() : resolved.amount();
        if (grossAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Allocated reward amount must be strictly greater than zero");
        }
        if (grossAmount.compareTo(resolved.amount()) != 0) {
            throw new BadRequestException(String.format(
                    "Requested allocated amount [%s] does not match authoritative reward calculation [%s]",
                    grossAmount, resolved.amount()));
        }

        String currency = request.getCurrency() != null && !request.getCurrency().isBlank()
                ? request.getCurrency().trim().toUpperCase()
                : resolved.currency().trim().toUpperCase();

        if (!currency.equalsIgnoreCase(resolved.currency())) {
            throw new BadRequestException(String.format(
                    "Currency [%s] does not match reward eligibility currency [%s]",
                    currency, resolved.currency()));
        }

        currencyPrecisionService.validateSupportedCurrency(currency);
        currencyPrecisionService.validateInputPrecision(grossAmount, currency);

        // 4. Resolve Reward Obligation Reference
        String rewardObligationReference = request.getRewardObligationReference() != null && !request.getRewardObligationReference().isBlank()
                ? request.getRewardObligationReference().trim()
                : "REW-OBL-" + submission.getId() + "-" + (resolved.eligibilityId() != null ? resolved.eligibilityId() : "STD");

        // Check if this reward obligation was already allocated
        Optional<ReferralRewardEscrowAllocationEntity> existingObligation =
                allocationRepository.findByCompanyIdAndRewardObligationReference(companyId, rewardObligationReference);
        if (existingObligation.isPresent()) {
            ReferralRewardEscrowAllocationEntity entity = existingObligation.get();
            log.info("Reward obligation [{}] already allocated, returning existing allocation [{}]",
                    rewardObligationReference, entity.getAllocationReference());
            if (conflictRegistry != null) {
                conflictRegistry.recordIdempotencyReplay(rewardObligationReference, "Reward obligation already allocated");
            }
            return toAllocationDto(entity);
        }

        // 5. Tax Withholding & Net Payable Resolution (Module 45 integration)
        BigDecimal taxWithholding = BigDecimal.ZERO;
        BigDecimal platformFee = BigDecimal.ZERO;
        String taxClassificationRef = null;
        Integer taxPolicyVersion = null;

        if (taxComplianceService != null) {
            try {
                ComplianceClearanceDto clearance = taxComplianceService.verifyComplianceClearance(companyId, rewardObligationReference);
                if (clearance != null) {
                    if (!clearance.isCleared()) {
                        throw new BusinessException(ErrorCode.REWARD_TAX_COMPLIANCE_BLOCKED,
                                "Reward tax compliance check blocked: " + clearance.getBlockingReason());
                    }
                    if (clearance.getWithholdingAmount() != null) {
                        taxWithholding = clearance.getWithholdingAmount();
                    }
                    taxClassificationRef = clearance.getClassificationReference();
                }
            } catch (BusinessException be) {
                throw be;
            } catch (Exception ex) {
                log.debug("Tax compliance check deferred or not configured for [{}]: {}", rewardObligationReference, ex.getMessage());
            }
        }

        BigDecimal netPayable = grossAmount.subtract(taxWithholding).subtract(platformFee);
        if (netPayable.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Net payable reward cannot be negative after deductions");
        }

        // 6. Concurrency & Deterministic Locking (Module 49 integration)
        String reservationReference = request.getReservationReference();
        CampaignBountyReservationEntity reservation = null;

        if (reservationReference != null && !reservationReference.isBlank()) {
            reservationReference = reservationReference.trim();
        } else {
            // Find existing reservation by obligation or referral
            Optional<CampaignBountyReservationEntity> resOpt =
                    reservationRepository.findByCompanyIdAndRewardObligationReference(companyId, rewardObligationReference);
            if (resOpt.isEmpty()) {
                resOpt = reservationRepository.findByReservationReference("RES-REF-" + submission.getId());
            }
            if (resOpt.isPresent()) {
                reservationReference = resOpt.get().getReservationReference();
            }
        }

        if (reservationReference != null && !reservationReference.isBlank()) {
            final String targetReservationReference = reservationReference.trim();
            if (lockCoordinator != null) {
                LockedFinancialHierarchy hierarchy = lockCoordinator.lockFundingBudgetAndReservation(
                        companyId, campaignId, currency, targetReservationReference);
                reservation = hierarchy.reservation();
            } else {
                reservation = reservationRepository.findWithLockByReservationReference(targetReservationReference)
                        .orElseThrow(() -> new ResourceNotFoundException("Bounty reservation not found: " + targetReservationReference));
            }

            // Validate reservation invariants
            if (!reservation.getCompanyId().equals(companyId) || !reservation.getCampaignId().equals(campaignId)) {
                throw new BadRequestException("Bounty reservation does not belong to specified company and campaign");
            }
            if (reservation.getStatus() == BountyReservationStatus.RELEASED
                    || reservation.getStatus() == BountyReservationStatus.CANCELLED
                    || reservation.getStatus() == BountyReservationStatus.EXPIRED) {
                throw new BusinessException(ErrorCode.INVALID_RESERVATION_STATE,
                        "Bounty reservation is in invalid state for allocation: " + reservation.getStatus());
            }
            if (reservation.getRemainingReservedAmount().compareTo(grossAmount) < 0) {
                throw new BusinessException(ErrorCode.INSUFFICIENT_ESCROW_RESERVATION,
                        String.format("Reservation remaining amount [%s] is less than required allocation amount [%s]",
                                reservation.getRemainingReservedAmount(), grossAmount));
            }

            // Update reservation status and remaining balance inside lock
            reservation.setConsumedAmount(reservation.getConsumedAmount().add(grossAmount));
            reservation.setRemainingReservedAmount(reservation.getRemainingReservedAmount().subtract(grossAmount));
            if (reservation.getRemainingReservedAmount().compareTo(BigDecimal.ZERO) == 0) {
                reservation.setStatus(BountyReservationStatus.CONSUMED);
            } else {
                reservation.setStatus(BountyReservationStatus.PARTIALLY_CONSUMED);
                reservation.setIsPartiallyConsumed(true);
            }
            reservation.setLastConsumptionReference(rewardObligationReference);
            reservation.setConsumedAt(LocalDateTime.now());
            reservationRepository.save(reservation);
        } else if (lockCoordinator != null) {
            lockCoordinator.lockFundingAndBudget(companyId, campaignId, currency);
        }

        // 7. Persist Escrow Allocation
        String allocationReference = "ESC-ALLOC-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        ReferralRewardEscrowAllocationEntity allocation = ReferralRewardEscrowAllocationEntity.builder()
                .allocationReference(allocationReference)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralSubmissionId(submission.getId())
                .rewardEligibilityId(resolved.eligibilityId())
                .rewardType(request.getRewardType() != null ? request.getRewardType() : RewardType.HIRING_MILESTONE)
                .beneficiaryUserId(beneficiaryUserId)
                .reservationId(reservation != null ? reservation.getId() : null)
                .reservationReference(reservationReference)
                .rewardObligationReference(rewardObligationReference)
                .grossAmount(grossAmount)
                .platformFeeAmount(platformFee)
                .withholdingTaxAmount(taxWithholding)
                .netPayableAmount(netPayable)
                .currency(currency)
                .status(EscrowAllocationStatus.ALLOCATED)
                .bountyRuleVersion(resolved.bountyRuleVersion() != null ? resolved.bountyRuleVersion() : 1)
                .taxPolicyVersion(taxPolicyVersion)
                .taxClassificationReference(taxClassificationRef)
                .idempotencyKey(idempotencyKey != null ? idempotencyKey : allocationReference)
                .sourceEventId(request.getSourceEventId())
                .correlationId(request.getCorrelationId())
                .allocationReason(request.getAllocationReason() != null ? request.getAllocationReason() : "Eligible referral reward allocated to escrow")
                .allocatedAt(LocalDateTime.now())
                .build();

        allocation = allocationRepository.saveAndFlush(allocation);

        // 8. Persist Pending Payable (1-to-1 with allocation)
        String payableReference = "PAY-REF-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        int retentionDays = request.getRetentionDays() != null && request.getRetentionDays() > 0 ? request.getRetentionDays() : 30;

        ReferralPendingPayableEntity payable = ReferralPendingPayableEntity.builder()
                .payableReference(payableReference)
                .allocationId(allocation.getId())
                .companyId(companyId)
                .campaignId(campaignId)
                .beneficiaryUserId(beneficiaryUserId)
                .referralSubmissionId(submission.getId())
                .rewardObligationReference(rewardObligationReference)
                .grossAmount(grossAmount)
                .taxWithheldAmount(taxWithholding)
                .netPayableAmount(netPayable)
                .currency(currency)
                .status(PendingPayableStatus.PENDING_MATURATION)
                .retentionDays(retentionDays)
                .maturationDueDate(LocalDateTime.now().plusDays(retentionDays))
                .build();

        payable = payableRepository.saveAndFlush(payable);

        // 9. Atomic Double-Entry Ledger Posting (Module 48 integration)
        if (ledgerService != null) {
            PostRewardJournalRequest journalReq = PostRewardJournalRequest.builder()
                    .companyId(companyId)
                    .rewardObligationReference(rewardObligationReference)
                    .classificationReference(taxClassificationRef != null ? taxClassificationRef : "REFERRAL_ESCROW_ALLOCATION")
                    .grossRewardAmount(grossAmount)
                    .netPayableRewardAmount(netPayable)
                    .withholdingTaxAmount(taxWithholding)
                    .platformCommissionAmount(platformFee)
                    .currency(currency)
                    .recipientUserId(beneficiaryUserId)
                    .description("Referral reward escrow allocation for obligation " + rewardObligationReference)
                    .build();

            JournalDto journal = ledgerService.postRewardClearanceJournal(journalReq, actorId);
            if (journal != null) {
                allocation.setLedgerJournalId(journal.getId());
                allocation.setLedgerJournalNumber(journal.getJournalNumber());
                allocationRepository.save(allocation);

                payable.setLedgerJournalId(journal.getId());
                payable.setLedgerJournalNumber(journal.getJournalNumber());
                payableRepository.save(payable);
            }
        }

        // 10. Audit Log
        recordAudit(allocation.getId(), payable.getId(), companyId, "ESCROW_ALLOCATED",
                null, EscrowAllocationStatus.ALLOCATED.name(), actorId, "SYSTEM",
                "Reward successfully allocated to escrow and pending payable created",
                idempotencyKey, request.getCorrelationId());

        return toAllocationDto(allocation, payable);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralRewardEscrowAllocationDto getEscrowAllocationById(Long companyId, Long allocationId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralRewardEscrowAllocationEntity entity = allocationRepository.findByIdAndCompanyId(allocationId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Escrow allocation not found with ID: " + allocationId));
        return toAllocationDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralRewardEscrowAllocationDto getEscrowAllocationByReference(Long companyId, String allocationReference, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralRewardEscrowAllocationEntity entity = allocationRepository.findByAllocationReference(allocationReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Escrow allocation not found with reference: " + allocationReference));
        if (!entity.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Access denied to escrow allocation from another tenant");
        }
        return toAllocationDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralPendingPayableDto getPendingPayableById(Long companyId, Long payableId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralPendingPayableEntity entity = payableRepository.findByIdAndCompanyId(payableId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Pending payable not found with ID: " + payableId));
        return toPayableDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralPendingPayableDto getPendingPayableByReference(Long companyId, String payableReference, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralPendingPayableEntity entity = payableRepository.findByPayableReference(payableReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Pending payable not found with reference: " + payableReference));
        if (!entity.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Access denied to pending payable from another tenant");
        }
        return toPayableDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralRewardEscrowAllocationDto> searchEscrowAllocations(
            Long companyId,
            Long campaignId,
            Long beneficiaryUserId,
            EscrowAllocationStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        Page<ReferralRewardEscrowAllocationEntity> page;

        if (campaignId != null) {
            page = allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable);
        } else if (beneficiaryUserId != null) {
            page = allocationRepository.findByCompanyIdAndBeneficiaryUserId(companyId, beneficiaryUserId, pageable);
        } else if (status != null) {
            page = allocationRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else {
            page = allocationRepository.findByCompanyId(companyId, pageable);
        }

        return page.map(this::toAllocationDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralPendingPayableDto> searchPendingPayables(
            Long companyId,
            Long campaignId,
            Long beneficiaryUserId,
            PendingPayableStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        Page<ReferralPendingPayableEntity> page;

        if (campaignId != null) {
            page = payableRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable);
        } else if (beneficiaryUserId != null) {
            page = payableRepository.findByCompanyIdAndBeneficiaryUserId(companyId, beneficiaryUserId, pageable);
        } else if (status != null) {
            page = payableRepository.findByCompanyIdAndStatus(companyId, status, pageable);
        } else {
            page = payableRepository.findByCompanyId(companyId, pageable);
        }

        return page.map(this::toPayableDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<EscrowAuditLogDto> getEscrowAuditLogs(
            Long companyId,
            Long allocationId,
            Pageable pageable,
            Authentication authentication
    ) {
        validateCompanyAccess(companyId, authentication);
        Page<ReferralEscrowAuditLogEntity> page;
        if (allocationId != null) {
            page = auditLogRepository.findByCompanyIdAndAllocationId(companyId, allocationId, pageable);
        } else {
            page = auditLogRepository.findByCompanyId(companyId, pageable);
        }
        return page.map(this::toAuditDto);
    }

    // ── Helper methods ──

    private record ResolvedRewardEligibility(Long eligibilityId, BigDecimal amount, String currency, Integer bountyRuleVersion) {}

    private ResolvedRewardEligibility resolveRewardEligibility(
            Long companyId,
            ReferralSubmissionEntity submission,
            AllocateRewardEscrowRequest request
    ) {
        if (request.getRewardEligibilityId() != null) {
            // Check hiring eligibility repository first
            Optional<ReferralHiringRewardEligibilityEntity> hireOpt =
                    hiringRewardEligibilityRepository.findById(request.getRewardEligibilityId());
            if (hireOpt.isPresent()) {
                ReferralHiringRewardEligibilityEntity e = hireOpt.get();
                if (!e.getCompanyId().equals(companyId)) {
                    throw new AccessDeniedException("Reward eligibility does not belong to company");
                }
                if (e.getStatus() != HiringRewardEligibilityStatus.ELIGIBLE) {
                    throw new BusinessException(ErrorCode.REWARD_NOT_ELIGIBLE_FOR_ESCROW,
                            "Referral hiring reward is not in ELIGIBLE state: " + e.getStatus());
                }
                return new ResolvedRewardEligibility(e.getId(), e.getRewardAmount(), e.getCurrency(), e.getRuleVersion());
            }

            // Check general eligibility repository
            Optional<ReferralRewardEligibilityEntity> genOpt =
                    generalRewardEligibilityRepository.findByIdAndCompanyId(request.getRewardEligibilityId(), companyId);
            if (genOpt.isPresent()) {
                ReferralRewardEligibilityEntity e = genOpt.get();
                if (e.getRewardStatus() != RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE && e.getRewardStatus() != RewardEligibilityStatus.MILESTONE_SATISFIED) {
                    throw new BusinessException(ErrorCode.REWARD_NOT_ELIGIBLE_FOR_ESCROW,
                            "Referral reward is not in eligible state: " + e.getRewardStatus());
                }
                return new ResolvedRewardEligibility(e.getId(), e.getBountyAmount(), e.getCurrency(), 1);
            }

            throw new ResourceNotFoundException("Reward eligibility record not found: " + request.getRewardEligibilityId());
        }

        // Automatic discovery by referralSubmissionId
        List<ReferralHiringRewardEligibilityEntity> hiringList =
                hiringRewardEligibilityRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submission.getId());
        for (ReferralHiringRewardEligibilityEntity h : hiringList) {
            if (h.getCompanyId().equals(companyId) && h.getStatus() == HiringRewardEligibilityStatus.ELIGIBLE) {
                return new ResolvedRewardEligibility(h.getId(), h.getRewardAmount(), h.getCurrency(), h.getRuleVersion());
            }
        }

        Optional<ReferralRewardEligibilityEntity> genOpt =
                generalRewardEligibilityRepository.findByReferralSubmissionIdAndCompanyId(submission.getId(), companyId);
        if (genOpt.isPresent() && (genOpt.get().getRewardStatus() == RewardEligibilityStatus.QUALIFIED_PENDING_MILESTONE || genOpt.get().getRewardStatus() == RewardEligibilityStatus.MILESTONE_SATISFIED)) {
            ReferralRewardEligibilityEntity e = genOpt.get();
            return new ResolvedRewardEligibility(e.getId(), e.getBountyAmount(), e.getCurrency(), 1);
        }

        // Fallback: if allocatedAmount is supplied in request and submission is valid, allow explicit allocation
        if (request.getAllocatedAmount() != null && request.getAllocatedAmount().compareTo(BigDecimal.ZERO) > 0) {
            String curr = request.getCurrency() != null ? request.getCurrency() : "USD";
            return new ResolvedRewardEligibility(null, request.getAllocatedAmount(), curr, 1);
        }

        throw new BusinessException(ErrorCode.REWARD_NOT_ELIGIBLE_FOR_ESCROW,
                "No ELIGIBLE reward record found for referral submission: " + submission.getId());
    }

    private void recordAudit(
            Long allocationId, Long payableId, Long companyId, String action,
            String prevStatus, String newStatus, Long actorId, String actorType,
            String reason, String idempotencyKey, String correlationId
    ) {
        try {
            ReferralEscrowAuditLogEntity audit = ReferralEscrowAuditLogEntity.builder()
                    .allocationId(allocationId)
                    .payableId(payableId)
                    .companyId(companyId)
                    .action(action)
                    .previousStatus(prevStatus)
                    .newStatus(newStatus)
                    .actorId(actorId)
                    .actorType(actorType != null ? actorType : "SYSTEM")
                    .reason(reason)
                    .idempotencyKey(idempotencyKey)
                    .correlationId(correlationId)
                    .build();
            auditLogRepository.save(audit);
        } catch (Exception ex) {
            log.warn("Failed to record escrow audit log: {}", ex.getMessage());
        }
    }

    private ReferralRewardEscrowAllocationDto toAllocationDto(ReferralRewardEscrowAllocationEntity entity) {
        ReferralPendingPayableDto payableDto = payableRepository.findByAllocationId(entity.getId())
                .map(this::toPayableDto)
                .orElse(null);
        return toAllocationDto(entity, payableDto);
    }

    private ReferralRewardEscrowAllocationDto toAllocationDto(ReferralRewardEscrowAllocationEntity entity, ReferralPendingPayableEntity payable) {
        return toAllocationDto(entity, payable != null ? toPayableDto(payable) : null);
    }

    private ReferralRewardEscrowAllocationDto toAllocationDto(ReferralRewardEscrowAllocationEntity entity, ReferralPendingPayableDto payableDto) {
        return ReferralRewardEscrowAllocationDto.builder()
                .id(entity.getId())
                .allocationReference(entity.getAllocationReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .rewardEligibilityId(entity.getRewardEligibilityId())
                .rewardType(entity.getRewardType())
                .beneficiaryUserId(entity.getBeneficiaryUserId())
                .reservationId(entity.getReservationId())
                .reservationReference(entity.getReservationReference())
                .rewardObligationReference(entity.getRewardObligationReference())
                .grossAmount(entity.getGrossAmount())
                .platformFeeAmount(entity.getPlatformFeeAmount())
                .withholdingTaxAmount(entity.getWithholdingTaxAmount())
                .netPayableAmount(entity.getNetPayableAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .bountyRuleVersion(entity.getBountyRuleVersion())
                .taxPolicyVersion(entity.getTaxPolicyVersion())
                .taxClassificationReference(entity.getTaxClassificationReference())
                .ledgerJournalId(entity.getLedgerJournalId())
                .ledgerJournalNumber(entity.getLedgerJournalNumber())
                .idempotencyKey(entity.getIdempotencyKey())
                .sourceEventId(entity.getSourceEventId())
                .correlationId(entity.getCorrelationId())
                .allocationReason(entity.getAllocationReason())
                .allocatedAt(entity.getAllocatedAt())
                .createdAt(entity.getCreatedAt())
                .pendingPayable(payableDto)
                .build();
    }

    private ReferralPendingPayableDto toPayableDto(ReferralPendingPayableEntity entity) {
        return ReferralPendingPayableDto.builder()
                .id(entity.getId())
                .payableReference(entity.getPayableReference())
                .allocationId(entity.getAllocationId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .beneficiaryUserId(entity.getBeneficiaryUserId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .rewardObligationReference(entity.getRewardObligationReference())
                .grossAmount(entity.getGrossAmount())
                .taxWithheldAmount(entity.getTaxWithheldAmount())
                .netPayableAmount(entity.getNetPayableAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .retentionDays(entity.getRetentionDays())
                .maturationDueDate(entity.getMaturationDueDate())
                .ledgerJournalId(entity.getLedgerJournalId())
                .ledgerJournalNumber(entity.getLedgerJournalNumber())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private EscrowAuditLogDto toAuditDto(ReferralEscrowAuditLogEntity entity) {
        return EscrowAuditLogDto.builder()
                .id(entity.getId())
                .allocationId(entity.getAllocationId())
                .payableId(entity.getPayableId())
                .companyId(entity.getCompanyId())
                .action(entity.getAction())
                .previousStatus(entity.getPreviousStatus())
                .newStatus(entity.getNewStatus())
                .actorId(entity.getActorId())
                .actorType(entity.getActorType())
                .reason(entity.getReason())
                .idempotencyKey(entity.getIdempotencyKey())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required");
        }
        boolean isSuperAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_SUPER_ADMIN") || a.getAuthority().equals("SUPER_ADMIN"));
        if (isSuperAdmin) {
            return;
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User does not have access to company: " + companyId);
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }
}
