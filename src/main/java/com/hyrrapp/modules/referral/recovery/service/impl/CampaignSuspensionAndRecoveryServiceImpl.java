package com.hyrrapp.modules.referral.recovery.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.dto.ReferralCampaignDto;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralCampaignLifecycleHistoryEntity;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.recovery.dto.*;
import com.hyrrapp.modules.referral.recovery.entity.CampaignBudgetRecoveryEntity;
import com.hyrrapp.modules.referral.recovery.enums.CampaignRecoveryStatus;
import com.hyrrapp.modules.referral.recovery.enums.RecoveryExecutionStatus;
import com.hyrrapp.modules.referral.recovery.repository.CampaignBudgetRecoveryRepository;
import com.hyrrapp.modules.referral.recovery.service.CampaignSuspensionAndRecoveryService;
import com.hyrrapp.modules.referral.repository.ReferralCampaignLifecycleHistoryRepository;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CampaignSuspensionAndRecoveryServiceImpl implements CampaignSuspensionAndRecoveryService {

    private final ReferralCampaignRepository campaignRepository;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final CampaignBudgetAllocationRepository allocationRepository;
    private final CampaignBudgetRecoveryRepository recoveryRepository;
    private final CompanyReferralFundingAccountRepository fundingAccountRepository;
    private final CompanyReferralFundingService companyFundingService;
    private final CampaignBudgetAuditLogRepository auditLogRepository;
    private final ReferralCampaignLifecycleHistoryRepository lifecycleHistoryRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher domainEventPublisher;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ReferralCampaignDto suspendCampaign(Long companyId, Long campaignId, SuspendCampaignRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);
        ReferralCampaignStatus previousStatus = campaign.getStatus();

        // Idempotency: If already suspended, return current state
        if (campaign.getStatus() == ReferralCampaignStatus.SUSPENDED) {
            log.info("Campaign {} is already suspended. Returning idempotently.", campaignId);
            return toCampaignDto(campaign);
        }

        // Terminal states cannot be suspended
        if (campaign.getStatus() == ReferralCampaignStatus.CANCELLED ||
                campaign.getStatus() == ReferralCampaignStatus.ARCHIVED ||
                campaign.getStatus() == ReferralCampaignStatus.CLOSED) {
            throw new BadRequestException("Cannot suspend campaign in terminal status: " + campaign.getStatus());
        }

        if (request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new BadRequestException("A substantive suspension reason (minimum 5 characters) is required");
        }

        LocalDateTime now = LocalDateTime.now();
        campaign.setStatus(ReferralCampaignStatus.SUSPENDED);
        campaign.setSuspendedAt(now);
        campaign.setSuspensionReason(request.getReason().trim());
        campaign.setUpdatedByUserId(actorId);
        ReferralCampaignEntity savedCampaign = campaignRepository.save(campaign);

        // Update budget state if budget exists
        budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId).ifPresent(budget -> {
            budget.setStatus(CampaignBudgetStatus.SUSPENDED);
            budget.setUpdatedByUserId(actorId);
            budgetRepository.save(budget);

            recordBudgetAuditLog(
                    budget, null, "CAMPAIGN_SUSPENDED",
                    budget.getAllocatedBudget(), budget.getAllocatedBudget(),
                    budget.getReservedAmount(), budget.getReservedAmount(),
                    budget.getConsumedAmount(), budget.getConsumedAmount(),
                    budget.getAvailableBudget(), budget.getAvailableBudget(),
                    BigDecimal.ZERO, budget.getCurrency(), actorId,
                    "Campaign suspended: " + request.getReason().trim()
            );
        });

        // Record lifecycle history
        recordLifecycleHistory(savedCampaign, previousStatus, ReferralCampaignStatus.SUSPENDED, request.getReason().trim(), actorId);

        publishDomainEvent(EventType.CAMPAIGN_SUSPENDED, savedCampaign.getId(), companyId, actorId, Map.of(
                "campaignId", campaignId,
                "previousStatus", previousStatus.name(),
                "reasonCode", request.getReasonCode() != null ? request.getReasonCode().name() : "MANUAL_SUSPENSION",
                "reason", request.getReason().trim()
        ));

        return toCampaignDto(savedCampaign);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ReferralCampaignDto resumeCampaign(Long companyId, Long campaignId, ResumeCampaignRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);
        ReferralCampaignStatus previousStatus = campaign.getStatus();

        // Idempotency: If already active, return current state
        if (campaign.getStatus() == ReferralCampaignStatus.ACTIVE) {
            log.info("Campaign {} is already active. Returning idempotently.", campaignId);
            return toCampaignDto(campaign);
        }

        // Only PAUSED or SUSPENDED campaigns can be resumed
        if (campaign.getStatus() != ReferralCampaignStatus.SUSPENDED && campaign.getStatus() != ReferralCampaignStatus.PAUSED) {
            throw new BadRequestException("Cannot resume campaign in status: " + campaign.getStatus()
                    + ". Only SUSPENDED or PAUSED campaigns may be resumed.");
        }

        // Validate scheduled end date
        LocalDateTime now = LocalDateTime.now();
        if (campaign.getEndDate() != null && campaign.getEndDate().isBefore(now)) {
            if (request != null && request.getNewEndDate() != null && request.getNewEndDate().isAfter(now)) {
                campaign.setEndDate(request.getNewEndDate());
            } else {
                throw new BadRequestException("Campaign scheduled end date (" + campaign.getEndDate()
                        + ") has already passed. Provide a new future end date in ResumeCampaignRequest to resume.");
            }
        }

        // Validate company funding account exists and is not closed
        CompanyReferralFundingAccountEntity fundingAccount = fundingAccountRepository
                .findByCompanyIdAndCurrency(companyId, campaign.getCurrency())
                .orElseThrow(() -> new ResourceNotFoundException("No funding account found for company " + companyId + " in " + campaign.getCurrency()));

        if (fundingAccount.getAvailableBalance().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException("Company funding account has negative available balance. Clear deficit before resuming campaign.");
        }

        // Update budget state
        budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId).ifPresent(budget -> {
            if (budget.isExhausted() || budget.getAvailableBudget().compareTo(BigDecimal.ZERO) <= 0) {
                budget.setStatus(CampaignBudgetStatus.EXHAUSTED);
            } else {
                budget.setStatus(CampaignBudgetStatus.ACTIVE);
            }
            budget.setUpdatedByUserId(actorId);
            budgetRepository.save(budget);

            recordBudgetAuditLog(
                    budget, null, "CAMPAIGN_RESUMED",
                    budget.getAllocatedBudget(), budget.getAllocatedBudget(),
                    budget.getReservedAmount(), budget.getReservedAmount(),
                    budget.getConsumedAmount(), budget.getConsumedAmount(),
                    budget.getAvailableBudget(), budget.getAvailableBudget(),
                    BigDecimal.ZERO, budget.getCurrency(), actorId,
                    "Campaign resumed from " + previousStatus
            );
        });

        campaign.setStatus(ReferralCampaignStatus.ACTIVE);
        campaign.setUpdatedByUserId(actorId);
        ReferralCampaignEntity savedCampaign = campaignRepository.save(campaign);

        recordLifecycleHistory(savedCampaign, previousStatus, ReferralCampaignStatus.ACTIVE,
                request != null && request.getNotes() != null ? request.getNotes() : "Campaign resumed", actorId);

        publishDomainEvent(EventType.CAMPAIGN_RESUMED, savedCampaign.getId(), companyId, actorId, Map.of(
                "campaignId", campaignId,
                "previousStatus", previousStatus.name()
        ));

        return toCampaignDto(savedCampaign);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignCancellationStatusDto cancelCampaign(Long companyId, Long campaignId, CancelCampaignRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);
        ReferralCampaignStatus previousStatus = campaign.getStatus();

        // Idempotency: If already cancelled, return existing cancellation status
        if (campaign.getStatus() == ReferralCampaignStatus.CANCELLED) {
            log.info("Campaign {} is already cancelled. Returning cancellation status idempotently.", campaignId);
            return buildCancellationStatus(campaign);
        }

        if (campaign.getStatus() == ReferralCampaignStatus.ARCHIVED) {
            throw new BadRequestException("Cannot cancel an archived campaign.");
        }

        if (request.getReason() == null || request.getReason().trim().length() < 5) {
            throw new BadRequestException("A substantive cancellation reason (minimum 5 characters) is required");
        }

        LocalDateTime now = LocalDateTime.now();
        campaign.setStatus(ReferralCampaignStatus.CANCELLED);
        campaign.setCancelledAt(now);
        campaign.setCancellationReason(request.getReason().trim());
        campaign.setUpdatedByUserId(actorId);
        ReferralCampaignEntity savedCampaign = campaignRepository.save(campaign);

        // Disposition outstanding reservations
        CampaignReferralBudgetEntity budget = budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId).orElse(null);
        int releasedCount = 0;
        int preservedCount = 0;
        BigDecimal totalReleasedAmount = BigDecimal.ZERO;

        if (budget != null) {
            List<CampaignBountyReservationEntity> reservations = reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId);

            boolean autoRelease = request.getReleaseUncommittedReservations() == null || Boolean.TRUE.equals(request.getReleaseUncommittedReservations());

            for (CampaignBountyReservationEntity res : reservations) {
                if (res.getStatus() == BountyReservationStatus.RESERVED || res.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED) {
                    BigDecimal remainingReserved = res.getRemainingReservedAmount();
                    boolean isEarnedObligation = isPreservedEarnedObligation(res);

                    if (!isEarnedObligation && autoRelease && remainingReserved.compareTo(BigDecimal.ZERO) > 0) {
                        // Safe release: return uncommitted reserve back to campaign available budget
                        budget.releaseReservation(remainingReserved);
                        res.setRemainingReservedAmount(BigDecimal.ZERO);
                        res.setStatus(res.isPartiallyConsumed() ? BountyReservationStatus.CONSUMED : BountyReservationStatus.RELEASED);
                        res.setReleasedAt(now);
                        res.setReleaseReason("Campaign cancelled: " + request.getReason().trim());
                        reservationRepository.save(res);
                        releasedCount++;
                        totalReleasedAmount = totalReleasedAmount.add(remainingReserved);

                        recordBudgetAuditLog(
                                budget, res.getId(), "BOUNTY_RESERVATION_RELEASED",
                                budget.getAllocatedBudget(), budget.getAllocatedBudget(),
                                budget.getReservedAmount().add(remainingReserved), budget.getReservedAmount(),
                                budget.getConsumedAmount(), budget.getConsumedAmount(),
                                budget.getAvailableBudget().subtract(remainingReserved), budget.getAvailableBudget(),
                                remainingReserved, budget.getCurrency(), actorId,
                                "Reservation released due to campaign cancellation"
                        );
                    } else {
                        // Preserved: Backs valid earned reward obligation
                        preservedCount++;
                    }
                }
            }

            budget.setStatus(CampaignBudgetStatus.CANCELLED);
            if (budget.getRecoveryStatus() == CampaignRecoveryStatus.NOT_REQUESTED) {
                budget.setRecoveryStatus(CampaignRecoveryStatus.PENDING);
            }
            budget.setUpdatedByUserId(actorId);
            budgetRepository.save(budget);

            recordBudgetAuditLog(
                    budget, null, "CAMPAIGN_CANCELLED",
                    budget.getAllocatedBudget(), budget.getAllocatedBudget(),
                    budget.getReservedAmount(), budget.getReservedAmount(),
                    budget.getConsumedAmount(), budget.getConsumedAmount(),
                    budget.getAvailableBudget(), budget.getAvailableBudget(),
                    BigDecimal.ZERO, budget.getCurrency(), actorId,
                    "Campaign cancelled: " + request.getReason().trim()
            );
        }

        recordLifecycleHistory(savedCampaign, previousStatus, ReferralCampaignStatus.CANCELLED, request.getReason().trim(), actorId);

        publishDomainEvent(EventType.CAMPAIGN_CANCELLED, savedCampaign.getId(), companyId, actorId, Map.of(
                "campaignId", campaignId,
                "previousStatus", previousStatus.name(),
                "reasonCode", request.getReasonCode() != null ? request.getReasonCode().name() : "MANUAL_CANCELLATION",
                "reason", request.getReason().trim(),
                "reservationsReleasedCount", releasedCount,
                "reservationsPreservedCount", preservedCount,
                "totalAmountReleased", totalReleasedAmount
        ));

        if (releasedCount > 0) {
            publishDomainEvent(EventType.CAMPAIGN_RESERVATIONS_RELEASED, savedCampaign.getId(), companyId, actorId, Map.of(
                    "campaignId", campaignId,
                    "releasedCount", releasedCount,
                    "totalAmountReleased", totalReleasedAmount
            ));
        }

        return buildCancellationStatus(savedCampaign);
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignCancellationStatusDto getCancellationStatus(Long companyId, Long campaignId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);
        return buildCancellationStatus(campaign);
    }

    @Override
    @Transactional(readOnly = true)
    public RecoverableBudgetDto getRecoverableBudget(Long companyId, Long campaignId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);
        CampaignReferralBudgetEntity budget = budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                .orElse(null);

        if (budget == null) {
            return RecoverableBudgetDto.builder()
                    .companyId(companyId)
                    .campaignId(campaignId)
                    .currency(campaign.getCurrency())
                    .allocatedBudget(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .reservedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .consumedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .availableBudget(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .recoveredAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .recoverableAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                    .activeReservationCount(0)
                    .preservedReservationCount(0)
                    .eligibleReservationCount(0)
                    .campaignStatus(campaign.getStatus())
                    .isEligibleForRecovery(false)
                    .ineligibilityReason("No budget record exists for this campaign")
                    .build();
        }

        List<CampaignBountyReservationEntity> reservations = reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId);
        int activeCount = 0;
        int preservedCount = 0;
        int eligibleCount = 0;

        for (CampaignBountyReservationEntity res : reservations) {
            if (res.getStatus() == BountyReservationStatus.RESERVED || res.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED) {
                activeCount++;
                if (isPreservedEarnedObligation(res)) {
                    preservedCount++;
                } else {
                    eligibleCount++;
                }
            }
        }

        boolean isEligible = (campaign.getStatus() == ReferralCampaignStatus.CANCELLED || campaign.getStatus() == ReferralCampaignStatus.CLOSED)
                && budget.getAvailableBudget().compareTo(BigDecimal.ZERO) > 0;

        String ineligibilityReason = null;
        if (campaign.getStatus() != ReferralCampaignStatus.CANCELLED && campaign.getStatus() != ReferralCampaignStatus.CLOSED) {
            ineligibilityReason = "Campaign must be CANCELLED or CLOSED before recovering unused budget. Current status: " + campaign.getStatus();
        } else if (budget.getAvailableBudget().compareTo(BigDecimal.ZERO) <= 0) {
            ineligibilityReason = "No available unused budget remaining to recover";
        }

        return RecoverableBudgetDto.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency(budget.getCurrency())
                .allocatedBudget(budget.getAllocatedBudget())
                .reservedAmount(budget.getReservedAmount())
                .consumedAmount(budget.getConsumedAmount())
                .availableBudget(budget.getAvailableBudget())
                .recoveredAmount(budget.getRecoveredAmount())
                .recoverableAmount(isEligible ? budget.getAvailableBudget() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .activeReservationCount(activeCount)
                .preservedReservationCount(preservedCount)
                .eligibleReservationCount(eligibleCount)
                .campaignStatus(campaign.getStatus())
                .isEligibleForRecovery(isEligible)
                .ineligibilityReason(ineligibilityReason)
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBudgetRecoveryDto recoverUnusedBudget(Long companyId, Long campaignId, RecoverUnusedBudgetRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        // 1. Idempotency Check
        if (request != null && request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<CampaignBudgetRecoveryEntity> existing = recoveryRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit for campaign budget recovery key: {}", request.getIdempotencyKey());
                return toRecoveryDto(existing.get());
            }
        }

        ReferralCampaignEntity campaign = findCampaignWithCompanyScope(companyId, campaignId);

        // 2. Validate Campaign Status permits recovery
        if (campaign.getStatus() != ReferralCampaignStatus.CANCELLED && campaign.getStatus() != ReferralCampaignStatus.CLOSED) {
            throw new IllegalStateException("Cannot recover budget from campaign in status: " + campaign.getStatus()
                    + ". Campaign must be CANCELLED or CLOSED.");
        }

        // 3. Lock Campaign Referral Budget
        CampaignReferralBudgetEntity budget = budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("No budget found for campaign " + campaignId));

        BigDecimal available = budget.getAvailableBudget();
        if (available.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalStateException("No available unused budget to recover. Current available budget is 0 " + budget.getCurrency());
        }

        // 4. Determine Recovery Amount
        BigDecimal amountToRecover;
        if (request != null && request.getAmount() != null) {
            amountToRecover = currencyPrecisionService.roundToCurrencyPrecision(request.getAmount(), budget.getCurrency(), RoundingMode.HALF_UP);
        } else {
            amountToRecover = available;
        }

        if (amountToRecover.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Recovery amount must be strictly greater than 0");
        }

        if (amountToRecover.compareTo(available) > 0) {
            throw new IllegalStateException("Requested recovery amount (" + amountToRecover + " " + budget.getCurrency()
                    + ") exceeds available uncommitted budget (" + available + " " + budget.getCurrency() + ")");
        }

        // 5. Lock Company Funding Account
        CompanyReferralFundingAccountEntity fundingAccount = fundingAccountRepository.findWithLockByCompanyIdAndCurrency(companyId, budget.getCurrency())
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found for company " + companyId + " in " + budget.getCurrency()));

        BigDecimal prevCompAvailable = fundingAccount.getAvailableBalance();
        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();

        // 6. Update Campaign Budget
        budget.decreaseAllocation(amountToRecover);
        budget.setRecoveredAmount(budget.getRecoveredAmount().add(amountToRecover));
        budget.setLastRecoveredAt(LocalDateTime.now());
        if (budget.getAvailableBudget().compareTo(BigDecimal.ZERO) == 0) {
            budget.setRecoveryStatus(CampaignRecoveryStatus.FULLY_RECOVERED);
        } else {
            budget.setRecoveryStatus(CampaignRecoveryStatus.PARTIALLY_RECOVERED);
        }
        budget.setUpdatedByUserId(actorId);
        CampaignReferralBudgetEntity savedBudget = budgetRepository.save(budget);

        // 7. Release Reservation back to Company Available Balance
        companyFundingService.releaseReservation(companyId, budget.getCurrency(), amountToRecover,
                "Unused budget recovered from Campaign " + campaignId);

        CompanyReferralFundingAccountEntity updatedAccount = fundingAccountRepository.findByCompanyIdAndCurrency(companyId, budget.getCurrency())
                .orElseThrow();
        BigDecimal newCompAvailable = updatedAccount.getAvailableBalance();

        // 8. Record Allocation Return
        String allocRef = "ALLOC-RECOV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CampaignBudgetAllocationEntity allocation = CampaignBudgetAllocationEntity.builder()
                .allocationReference(allocRef)
                .budget(savedBudget)
                .companyId(companyId)
                .campaignId(campaignId)
                .allocationType(BudgetAllocationType.RETURN_TO_COMPANY)
                .amount(amountToRecover)
                .currency(budget.getCurrency())
                .previousAllocatedBudget(prevAllocated)
                .newAllocatedBudget(savedBudget.getAllocatedBudget())
                .notes("Unused budget recovered to company funding. " + (request != null && request.getNotes() != null ? request.getNotes() : ""))
                .allocatedByUserId(actorId)
                .build();
        allocationRepository.save(allocation);

        // 9. Record Budget Recovery Entity
        String recovRef = "RECOV-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CampaignBudgetRecoveryEntity recovery = CampaignBudgetRecoveryEntity.builder()
                .recoveryReference(recovRef)
                .companyId(companyId)
                .campaignId(campaignId)
                .budget(savedBudget)
                .currency(budget.getCurrency())
                .recoveredAmount(amountToRecover)
                .previousAllocatedBudget(prevAllocated)
                .newAllocatedBudget(savedBudget.getAllocatedBudget())
                .previousCompanyAvailableBalance(prevCompAvailable)
                .newCompanyAvailableBalance(newCompAvailable)
                .recoveryStatus(RecoveryExecutionStatus.COMPLETED)
                .idempotencyKey(request != null && request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .reasonCode(request != null && request.getReasonCode() != null ? request.getReasonCode().trim() : "STANDARD_RECOVERY")
                .recoveryReason(request != null && request.getNotes() != null ? request.getNotes().trim() : "Unused campaign allocation recovered to company available balance")
                .recoveredByUserId(actorId)
                .build();
        CampaignBudgetRecoveryEntity savedRecovery = recoveryRepository.save(recovery);

        // 10. Audit Log & Domain Event
        recordBudgetAuditLog(
                savedBudget, null, "CAMPAIGN_BUDGET_RECOVERED",
                prevAllocated, savedBudget.getAllocatedBudget(),
                prevReserved, savedBudget.getReservedAmount(),
                prevConsumed, savedBudget.getConsumedAmount(),
                prevAvailable, savedBudget.getAvailableBudget(),
                amountToRecover, budget.getCurrency(), actorId,
                "Unused budget recovered: " + amountToRecover + " " + budget.getCurrency()
        );

        publishDomainEvent(EventType.CAMPAIGN_BUDGET_RECOVERED, savedRecovery.getId(), companyId, actorId, Map.of(
                "campaignId", campaignId,
                "recoveryReference", recovRef,
                "recoveredAmount", amountToRecover,
                "currency", budget.getCurrency(),
                "remainingAvailableBudget", savedBudget.getAvailableBudget(),
                "newCompanyAvailableBalance", newCompAvailable
        ));

        return toRecoveryDto(savedRecovery);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignBudgetRecoveryDto> listRecoveries(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        return recoveryRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable)
                .map(this::toRecoveryDto);
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private boolean isPreservedEarnedObligation(CampaignBountyReservationEntity reservation) {
        if (reservation == null) return false;
        String ref = reservation.getRewardObligationReference();
        if (ref == null) return false;
        String upper = ref.toUpperCase();
        // Preserves obligations that have achieved qualified milestones or verified joining
        return upper.contains("EARNED") || upper.contains("HIRE") || upper.contains("VERIFIED") || upper.contains("CONFIRMED");
    }

    private CampaignCancellationStatusDto buildCancellationStatus(ReferralCampaignEntity campaign) {
        CampaignReferralBudgetEntity budget = budgetRepository.findByCompanyIdAndCampaignId(campaign.getCompanyId(), campaign.getId())
                .orElse(null);

        List<CampaignBountyReservationEntity> reservations = reservationRepository.findByCompanyIdAndCampaignId(campaign.getCompanyId(), campaign.getId());

        int activeCount = 0;
        int preservedCount = 0;
        int releasedCount = 0;

        for (CampaignBountyReservationEntity res : reservations) {
            if (res.getStatus() == BountyReservationStatus.RELEASED) {
                releasedCount++;
            } else if (res.getStatus() == BountyReservationStatus.RESERVED || res.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED) {
                activeCount++;
                if (isPreservedEarnedObligation(res)) {
                    preservedCount++;
                }
            }
        }

        BigDecimal allocated = budget != null ? budget.getAllocatedBudget() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal reserved = budget != null ? budget.getReservedAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal consumed = budget != null ? budget.getConsumedAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal available = budget != null ? budget.getAvailableBudget() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal recovered = budget != null ? budget.getRecoveredAmount() : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        CampaignRecoveryStatus recovStatus = budget != null ? budget.getRecoveryStatus() : CampaignRecoveryStatus.NOT_REQUESTED;

        return CampaignCancellationStatusDto.builder()
                .campaignId(campaign.getId())
                .campaignCode(campaign.getCampaignCode())
                .campaignName(campaign.getName())
                .companyId(campaign.getCompanyId())
                .status(campaign.getStatus())
                .cancelledAt(campaign.getCancelledAt())
                .cancellationReason(campaign.getCancellationReason())
                .currency(campaign.getCurrency())
                .totalAllocatedBudget(allocated)
                .reservedAmount(reserved)
                .consumedAmount(consumed)
                .availableBudget(available)
                .recoveredAmount(recovered)
                .recoverableBudgetAmount(available)
                .activeReservationCount(activeCount)
                .preservedReservationCount(preservedCount)
                .releasedReservationCount(releasedCount)
                .recoveryStatus(recovStatus)
                .build();
    }

    private ReferralCampaignEntity findCampaignWithCompanyScope(Long companyId, Long campaignId) {
        return campaignRepository.findById(campaignId)
                .filter(c -> c.getCompanyId().equals(companyId))
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign " + campaignId + " not found for company " + companyId));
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
                .orElseThrow(() -> new UnauthorizedException("User not found: " + authentication.getName()));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User is not an active member of company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("User must have COMPANY_OWNER or COMPANY_ADMIN role within the company to perform this operation");
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }

    private void recordLifecycleHistory(ReferralCampaignEntity campaign, ReferralCampaignStatus fromStatus,
                                        ReferralCampaignStatus toStatus, String reason, Long actorId) {
        ReferralCampaignLifecycleHistoryEntity history = ReferralCampaignLifecycleHistoryEntity.builder()
                .campaignId(campaign.getId())
                .companyId(campaign.getCompanyId())
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .transitionReason(reason)
                .actorUserId(actorId)
                .transitionTimestamp(LocalDateTime.now())
                .build();
        lifecycleHistoryRepository.save(history);
    }

    private void recordBudgetAuditLog(CampaignReferralBudgetEntity budget, Long reservationId, String actionType,
                                     BigDecimal prevAlloc, BigDecimal newAlloc,
                                     BigDecimal prevRes, BigDecimal newRes,
                                     BigDecimal prevCons, BigDecimal newCons,
                                     BigDecimal prevAvail, BigDecimal newAvail,
                                     BigDecimal delta, String currency, Long actorId, String reason) {
        CampaignBudgetAuditLogEntity logEntity = CampaignBudgetAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .budgetId(budget.getId())
                .companyId(budget.getCompanyId())
                .campaignId(budget.getCampaignId())
                .reservationId(reservationId)
                .actionType(actionType)
                .previousAllocated(prevAlloc)
                .newAllocated(newAlloc)
                .previousReserved(prevRes)
                .newReserved(newRes)
                .previousConsumed(prevCons)
                .newConsumed(newCons)
                .previousAvailable(prevAvail)
                .newAvailable(newAvail)
                .deltaAmount(delta)
                .currency(currency)
                .actorId(actorId)
                .reason(reason)
                .build();
        auditLogRepository.save(logEntity);
    }

    private void publishDomainEvent(EventType eventType, Long aggregateId, Long companyId, Long actorId, Map<String, Object> payload) {
        try {
            DomainEvent event = DomainEvent.builder()
                    .eventType(eventType)
                    .aggregateType("CampaignReferralBudget")
                    .aggregateId(aggregateId)
                    .userId(actorId)
                    .tenantId(String.valueOf(companyId))
                    .correlationId(UUID.randomUUID().toString())
                    .payload(payload)
                    .build();
            domainEventPublisher.publish(event);
        } catch (Exception e) {
            log.warn("Failed to publish domain event {}: {}", eventType, e.getMessage());
        }
    }

    private CampaignBudgetRecoveryDto toRecoveryDto(CampaignBudgetRecoveryEntity entity) {
        return CampaignBudgetRecoveryDto.builder()
                .id(entity.getId())
                .recoveryReference(entity.getRecoveryReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .budgetId(entity.getBudget() != null ? entity.getBudget().getId() : null)
                .currency(entity.getCurrency())
                .recoveredAmount(entity.getRecoveredAmount())
                .previousAllocatedBudget(entity.getPreviousAllocatedBudget())
                .newAllocatedBudget(entity.getNewAllocatedBudget())
                .previousCompanyAvailableBalance(entity.getPreviousCompanyAvailableBalance())
                .newCompanyAvailableBalance(entity.getNewCompanyAvailableBalance())
                .recoveryStatus(entity.getRecoveryStatus())
                .idempotencyKey(entity.getIdempotencyKey())
                .reasonCode(entity.getReasonCode())
                .recoveryReason(entity.getRecoveryReason())
                .recoveredByUserId(entity.getRecoveredByUserId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ReferralCampaignDto toCampaignDto(ReferralCampaignEntity entity) {
        return ReferralCampaignDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignCode(entity.getCampaignCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .referralType(entity.getReferralType())
                .status(entity.getStatus())
                .bountyAmount(entity.getBountyAmount())
                .currency(entity.getCurrency())
                .maxBountyCap(entity.getMaxBountyCap())
                .startDate(entity.getStartDate())
                .endDate(entity.getEndDate())
                .ownerUserId(entity.getOwnerUserId())
                .createdByUserId(entity.getCreatedByUserId())
                .updatedByUserId(entity.getUpdatedByUserId())
                .adminNotes(entity.getAdminNotes())
                .activatedAt(entity.getActivatedAt())
                .closedAt(entity.getClosedAt())
                .suspendedAt(entity.getSuspendedAt())
                .suspensionReason(entity.getSuspensionReason())
                .cancelledAt(entity.getCancelledAt())
                .cancellationReason(entity.getCancellationReason())
                .archivedAt(entity.getArchivedAt())
                .policyVersionId(entity.getPolicyVersionId())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .allowedNextStatuses(entity.getStatus().getAllowedNextStatuses())
                .build();
    }
}
