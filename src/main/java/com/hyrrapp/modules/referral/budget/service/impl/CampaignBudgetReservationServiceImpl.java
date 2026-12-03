package com.hyrrapp.modules.referral.budget.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.event.DomainEvent;
import com.hyrrapp.modules.automation.event.DomainEventPublisher;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.budget.dto.*;
import com.hyrrapp.modules.referral.budget.entity.*;
import com.hyrrapp.modules.referral.budget.enums.BountyReservationStatus;
import com.hyrrapp.modules.referral.budget.enums.BudgetAllocationType;
import com.hyrrapp.modules.referral.budget.enums.CampaignBudgetStatus;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.budget.service.CampaignBudgetReservationService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.funding.service.CompanyReferralFundingService;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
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
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CampaignBudgetReservationServiceImpl implements CampaignBudgetReservationService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final ReferralCampaignRepository campaignRepository;
    private final CompanyReferralFundingService companyFundingService;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBudgetAllocationRepository allocationRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final CampaignBudgetAuditLogRepository auditLogRepository;
    private final DomainEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService currencyPrecisionService;
    private final com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService budgetConsumptionAndLimitService;

    @Autowired(required = false)
    private ReferralFinancialLockCoordinator lockCoordinator;

    @Autowired(required = false)
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    public void setLockCoordinator(ReferralFinancialLockCoordinator lockCoordinator) {
        this.lockCoordinator = lockCoordinator;
    }

    public void setConflictRegistry(ReferralConcurrencyConflictRegistry conflictRegistry) {
        this.conflictRegistry = conflictRegistry;
    }

    private static final String DEFAULT_CURRENCY = "USD";

    @Override
    @Transactional
    public CampaignBudgetDto getOrCreateCampaignBudget(Long companyId, Long campaignId, String currency, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = validateCampaignBelongsToCompany(companyId, campaignId);

        String curr = resolveCurrency(currency, campaign.getCurrency());
        CampaignReferralBudgetEntity budget = budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseGet(() -> createBudgetInternal(companyId, campaignId, curr, resolveUserId(authentication)));

        return toBudgetDto(budget);
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignBudgetDto getCampaignBudget(Long companyId, Long campaignId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        CampaignReferralBudgetEntity budget = budgetRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("No referral budget found for campaign " + campaignId));

        return toBudgetDto(budget);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBudgetAllocationDto allocateBudget(Long companyId, Long campaignId, AllocateCampaignBudgetRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = validateCampaignBelongsToCompany(companyId, campaignId);
        Long actorId = resolveUserId(authentication);

        String curr = resolveCurrency(request.getCurrency(), campaign.getCurrency());
        validateMonetaryAmount(request.getAmount(), curr);
        currencyPrecisionService.assertSameCurrency(campaign.getCurrency(), curr, "Campaign budget allocation");

        if (campaign.getStatus() == ReferralCampaignStatus.CANCELLED ||
                campaign.getStatus() == ReferralCampaignStatus.ARCHIVED ||
                campaign.getStatus() == ReferralCampaignStatus.CLOSED ||
                campaign.getStatus() == ReferralCampaignStatus.SUSPENDED) {
            throw new IllegalStateException("Cannot allocate budget to campaign in status: " + campaign.getStatus());
        }

        // Idempotency defense
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<CampaignBudgetAllocationEntity> existing = allocationRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existing.isPresent()) {
                log.info("Idempotent hit for campaign budget allocation key: {}", request.getIdempotencyKey());
                return toAllocationDto(existing.get());
            }
        }

        // 1. Reserve funds from company referral funding account (ensures available company balance >= amount)
        companyFundingService.reserveFunds(companyId, curr, request.getAmount(), "Allocated to Campaign " + campaignId);

        // 2. Lock or create campaign referral budget
        CampaignReferralBudgetEntity budget = budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseGet(() -> createBudgetInternal(companyId, campaignId, curr, actorId));

        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();

        // 3. Credit allocated budget
        budget.increaseAllocation(request.getAmount());
        budget.setUpdatedByUserId(actorId);
        CampaignReferralBudgetEntity savedBudget = budgetRepository.save(budget);

        // 4. Record allocation history
        String allocRef = "ALLOC-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CampaignBudgetAllocationEntity allocation = CampaignBudgetAllocationEntity.builder()
                .allocationReference(allocRef)
                .budget(savedBudget)
                .companyId(companyId)
                .campaignId(campaignId)
                .allocationType(prevAllocated.compareTo(BigDecimal.ZERO) == 0 ? BudgetAllocationType.INITIAL_ALLOCATION : BudgetAllocationType.INCREASE)
                .amount(request.getAmount().setScale(2, RoundingMode.HALF_UP))
                .currency(curr)
                .previousAllocatedBudget(prevAllocated)
                .newAllocatedBudget(savedBudget.getAllocatedBudget())
                .idempotencyKey(request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .notes(request.getNotes())
                .allocatedByUserId(actorId)
                .build();
        CampaignBudgetAllocationEntity savedAllocation = allocationRepository.save(allocation);

        // 5. Append audit log
        recordBudgetAuditLog(
                savedBudget,
                null,
                "CAMPAIGN_BUDGET_ALLOCATED",
                prevAllocated,
                savedBudget.getAllocatedBudget(),
                prevReserved,
                savedBudget.getReservedAmount(),
                prevConsumed,
                savedBudget.getConsumedAmount(),
                prevAvailable,
                savedBudget.getAvailableBudget(),
                request.getAmount().setScale(2, RoundingMode.HALF_UP),
                curr,
                actorId,
                request.getNotes() != null ? request.getNotes() : "Campaign budget allocation from company funding"
        );

        // 6. Publish domain event
        publishDomainEvent(EventType.CAMPAIGN_BUDGET_ALLOCATED, savedBudget.getId(), companyId, actorId, Map.of(
                "allocationReference", allocRef,
                "campaignId", campaignId,
                "amount", request.getAmount(),
                "currency", curr,
                "newAllocatedBudget", savedBudget.getAllocatedBudget(),
                "availableBudget", savedBudget.getAvailableBudget()
        ));

        return toAllocationDto(savedAllocation);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBudgetDto modifyBudget(Long companyId, Long campaignId, ModifyCampaignBudgetRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);
        Long actorId = resolveUserId(authentication);

        CampaignReferralBudgetEntity budget = budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("No budget found for campaign " + campaignId));

        validateMonetaryAmount(request.getAmount(), budget.getCurrency());

        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();
        BigDecimal delta = currencyPrecisionService.roundToCurrencyPrecision(request.getAmount(), budget.getCurrency(), RoundingMode.HALF_UP);

        if (request.getAction() == BudgetAllocationType.INCREASE) {
            // Reserve additional funds from company funding account
            companyFundingService.reserveFunds(companyId, budget.getCurrency(), delta, "Budget Increase for Campaign " + campaignId);
            budget.increaseAllocation(delta);
        } else if (request.getAction() == BudgetAllocationType.DECREASE || request.getAction() == BudgetAllocationType.RETURN_TO_COMPANY) {
            // Check commitments and reduce allocation
            budget.decreaseAllocation(delta);
            // Release funds back to company available balance
            companyFundingService.releaseReservation(companyId, budget.getCurrency(), delta, "Budget Reduction from Campaign " + campaignId);
        } else {
            throw new BadRequestException("Unsupported modification action: " + request.getAction());
        }

        budget.setUpdatedByUserId(actorId);
        CampaignReferralBudgetEntity saved = budgetRepository.save(budget);

        // Record allocation change
        String allocRef = "ALLOC-MOD-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CampaignBudgetAllocationEntity allocation = CampaignBudgetAllocationEntity.builder()
                .allocationReference(allocRef)
                .budget(saved)
                .companyId(companyId)
                .campaignId(campaignId)
                .allocationType(request.getAction())
                .amount(delta)
                .currency(budget.getCurrency())
                .previousAllocatedBudget(prevAllocated)
                .newAllocatedBudget(saved.getAllocatedBudget())
                .notes(request.getNotes())
                .allocatedByUserId(actorId)
                .build();
        allocationRepository.save(allocation);

        recordBudgetAuditLog(
                saved,
                null,
                "CAMPAIGN_BUDGET_MODIFIED",
                prevAllocated,
                saved.getAllocatedBudget(),
                prevReserved,
                saved.getReservedAmount(),
                prevConsumed,
                saved.getConsumedAmount(),
                prevAvailable,
                saved.getAvailableBudget(),
                delta,
                budget.getCurrency(),
                actorId,
                request.getNotes() != null ? request.getNotes() : "Campaign budget modified via " + request.getAction()
        );

        publishDomainEvent(EventType.CAMPAIGN_BUDGET_MODIFIED, saved.getId(), companyId, actorId, Map.of(
                "action", request.getAction().name(),
                "campaignId", campaignId,
                "deltaAmount", delta,
                "newAllocatedBudget", saved.getAllocatedBudget(),
                "availableBudget", saved.getAvailableBudget()
        ));

        return toBudgetDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBountyReservationDto reserveBounty(Long companyId, Long campaignId, CreateBountyReservationRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralCampaignEntity campaign = validateCampaignBelongsToCompany(companyId, campaignId);
        Long actorId = resolveUserId(authentication);

        String curr = resolveCurrency(request.getCurrency(), campaign.getCurrency());
        validateMonetaryAmount(request.getAmount(), curr);
        currencyPrecisionService.assertSameCurrency(campaign.getCurrency(), curr, "Campaign bounty reservation");

        // Check duplicate obligation reference (must not reserve twice for same obligation)
        Optional<CampaignBountyReservationEntity> existingObligation = reservationRepository
                .findByCompanyIdAndRewardObligationReference(companyId, request.getRewardObligationReference().trim());

        if (existingObligation.isPresent()) {
            CampaignBountyReservationEntity existing = existingObligation.get();
            if (existing.getStatus() == BountyReservationStatus.RESERVED) {
                log.info("Idempotent bounty reservation hit for obligation: {}", request.getRewardObligationReference());
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay(request.getRewardObligationReference(), "Idempotent bounty reservation hit");
                }
                return toReservationDto(existing);
            } else {
                if (conflictRegistry != null) {
                    conflictRegistry.recordConcurrentTransitionBlocked("CAMPAIGN_BOUNTY_RESERVATION", request.getRewardObligationReference(),
                            "Reward obligation already in terminal state: " + existing.getStatus());
                }
                throw new IllegalStateException("Reward obligation " + request.getRewardObligationReference()
                        + " is already in terminal state: " + existing.getStatus());
            }
        }

        // Idempotency key check
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<CampaignBountyReservationEntity> existingKey = reservationRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existingKey.isPresent()) {
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay(request.getIdempotencyKey().trim(), "Idempotency key hit for reservation");
                }
                return toReservationDto(existingKey.get());
            }
        }

        // Lock campaign referral budget (Level 2)
        CampaignReferralBudgetEntity budget = (lockCoordinator != null)
                ? lockCoordinator.lockCampaignBudget(companyId, campaignId)
                : budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)
                        .orElseThrow(() -> new ResourceNotFoundException("No budget found for campaign " + campaignId));

        if (budget.getStatus() == CampaignBudgetStatus.CLOSED ||
                budget.getStatus() == CampaignBudgetStatus.PAUSED ||
                budget.getStatus() == CampaignBudgetStatus.SUSPENDED ||
                budget.getStatus() == CampaignBudgetStatus.CANCELLED) {
            throw new IllegalStateException("Cannot reserve bounties on campaign budget in state: " + budget.getStatus());
        }

        BigDecimal delta = request.getAmount().setScale(2, RoundingMode.HALF_UP);

        // Enforce authoritative financial limits (M42)
        budgetConsumptionAndLimitService.checkAndEnforceReservationLimits(companyId, campaignId, delta, curr);

        // Check available budget exhaustion
        if (budget.getAvailableBudget().compareTo(delta) < 0) {
            if (!budget.isExhausted()) {
                budget.setExhausted(true);
                budget.setExhaustedAt(LocalDateTime.now());
                budget.setStatus(CampaignBudgetStatus.EXHAUSTED);
                budgetRepository.save(budget);

                publishDomainEvent(EventType.CAMPAIGN_BUDGET_EXHAUSTED, budget.getId(), companyId, actorId, Map.of(
                        "campaignId", campaignId,
                        "availableBudget", budget.getAvailableBudget(),
                        "requestedAmount", delta
                ));
            }
            throw new IllegalStateException("Insufficient available campaign budget for reservation. Available: "
                    + budget.getAvailableBudget() + " " + curr + ", Requested: " + delta + " " + curr);
        }

        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();

        // Deduct from available, add to reserved
        budget.reserveBounty(delta);
        budget.setUpdatedByUserId(actorId);
        CampaignReferralBudgetEntity savedBudget = budgetRepository.save(budget);

        // Create reservation record
        String resRef = "RES-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int holdDays = request.getHoldDurationDays() != null && request.getHoldDurationDays() > 0 ? request.getHoldDurationDays() : 30;

        CampaignBountyReservationEntity reservation = CampaignBountyReservationEntity.builder()
                .reservationReference(resRef)
                .budget(savedBudget)
                .companyId(companyId)
                .campaignId(campaignId)
                .referralId(request.getReferralId())
                .applicationId(request.getApplicationId())
                .rewardObligationReference(request.getRewardObligationReference().trim())
                .reservedAmount(delta)
                .consumedAmount(BigDecimal.ZERO)
                .remainingReservedAmount(delta)
                .currency(curr)
                .status(BountyReservationStatus.RESERVED)
                .idempotencyKey(request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .holdExpiresAt(LocalDateTime.now().plusDays(holdDays))
                .createdByUserId(actorId)
                .build();
        CampaignBountyReservationEntity savedReservation = reservationRepository.save(reservation);

        // Audit log
        recordBudgetAuditLog(
                savedBudget,
                savedReservation.getId(),
                "BOUNTY_RESERVED",
                prevAllocated,
                savedBudget.getAllocatedBudget(),
                prevReserved,
                savedBudget.getReservedAmount(),
                prevConsumed,
                savedBudget.getConsumedAmount(),
                prevAvailable,
                savedBudget.getAvailableBudget(),
                delta,
                curr,
                actorId,
                "Bounty reserved for obligation: " + request.getRewardObligationReference()
        );

        publishDomainEvent(EventType.BOUNTY_RESERVATION_CREATED, savedReservation.getId(), companyId, actorId, Map.of(
                "reservationReference", resRef,
                "campaignId", campaignId,
                "amount", delta,
                "currency", curr,
                "obligationReference", request.getRewardObligationReference(),
                "remainingAvailableBudget", savedBudget.getAvailableBudget()
        ));

        return toReservationDto(savedReservation);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBountyReservationDto releaseBountyReservation(Long companyId, Long campaignId, String reservationReference, ReleaseBountyReservationRequest request, Authentication authentication) {
        return budgetConsumptionAndLimitService.releaseReservation(companyId, campaignId, reservationReference, request, authentication);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBountyReservationDto consumeBountyReservation(Long companyId, Long campaignId, String reservationReference, ConsumeBountyReservationRequest request, Authentication authentication) {
        return budgetConsumptionAndLimitService.consumeReservation(companyId, campaignId, reservationReference, request, authentication);
    }

    @Override
    @Transactional(readOnly = true)
    public CampaignBountyReservationDto getReservation(Long companyId, Long campaignId, String reservationReference, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        CampaignBountyReservationEntity reservation = reservationRepository.findByReservationReference(reservationReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with reference: " + reservationReference));

        if (!reservation.getCompanyId().equals(companyId) || !reservation.getCampaignId().equals(campaignId)) {
            throw new AccessDeniedException("Reservation does not belong to specified company and campaign");
        }
        return toReservationDto(reservation);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignBountyReservationDto> getReservations(Long companyId, Long campaignId, BountyReservationStatus status, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        Page<CampaignBountyReservationEntity> page = status != null
                ? reservationRepository.findByCompanyIdAndCampaignIdAndStatus(companyId, campaignId, status, pageable)
                : reservationRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable);

        return page.map(this::toReservationDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignBudgetAllocationDto> getAllocations(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        return allocationRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable)
                .map(this::toAllocationDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CampaignBudgetAuditLogDto> getAuditLogs(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        validateCampaignBelongsToCompany(companyId, campaignId);

        return auditLogRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable)
                .map(this::toAuditLogDto);
    }

    // ── Helper & Validation Routines ──

    private CampaignReferralBudgetEntity createBudgetInternal(Long companyId, Long campaignId, String currency, Long actorId) {
        String budgetCode = "BUDGET-COMP-" + companyId + "-CAMP-" + campaignId;
        CampaignReferralBudgetEntity budget = CampaignReferralBudgetEntity.builder()
                .budgetCode(budgetCode)
                .companyId(companyId)
                .campaignId(campaignId)
                .currency(currency)
                .allocatedBudget(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .reservedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .consumedAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .availableBudget(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .status(CampaignBudgetStatus.ACTIVE)
                .isExhausted(false)
                .createdByUserId(actorId)
                .updatedByUserId(actorId)
                .build();

        CampaignReferralBudgetEntity saved = budgetRepository.save(budget);
        log.info("Initialized new campaign referral budget {} for company {} campaign {}", budgetCode, companyId, campaignId);
        return saved;
    }

    private void validateCompanyAccess(Long companyId, Authentication authentication) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required");
        }
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new UnauthorizedException("Authentication required to access campaign budgets");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + companyId));

        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found for active credentials: " + userEmail));

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SYSTEM_ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return;
        }

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Access denied: You do not belong to company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Insufficient financial privileges: Only Company Owners and Admins can manage campaign budgets");
        }
    }

    private ReferralCampaignEntity validateCampaignBelongsToCompany(Long companyId, Long campaignId) {
        ReferralCampaignEntity campaign = campaignRepository.findById(campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("Referral campaign not found with ID: " + campaignId));

        if (!campaign.getCompanyId().equals(companyId)) {
            throw new AccessDeniedException("Campaign " + campaignId + " does not belong to company " + companyId);
        }
        return campaign;
    }

    private void validateMonetaryAmount(BigDecimal amount, String currency) {
        if (amount == null) {
            throw new BadRequestException("Monetary amount is required");
        }
        if (amount.compareTo(BigDecimal.valueOf(0.01)) < 0) {
            throw new BadRequestException("Monetary amount must be at least 0.01");
        }
        if (amount.compareTo(BigDecimal.valueOf(10_000_000.00)) > 0) {
            throw new BadRequestException("Monetary amount exceeds single operation ceiling of 10,000,000.00");
        }
        currencyPrecisionService.validateInputPrecision(amount, currency);
    }

    private String resolveCurrency(String requestedCurrency, String defaultCurrency) {
        String curr;
        if (requestedCurrency != null && !requestedCurrency.isBlank()) {
            curr = requestedCurrency.trim().toUpperCase();
        } else if (defaultCurrency != null && !defaultCurrency.isBlank()) {
            curr = defaultCurrency.trim().toUpperCase();
        } else {
            curr = DEFAULT_CURRENCY;
        }
        currencyPrecisionService.validateSupportedCurrency(curr);
        return curr;
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName().trim().toLowerCase())
                .map(User::getId)
                .orElse(null);
    }

    private void recordBudgetAuditLog(
            CampaignReferralBudgetEntity budget,
            Long reservationId,
            String actionType,
            BigDecimal prevAlloc,
            BigDecimal newAlloc,
            BigDecimal prevRes,
            BigDecimal newRes,
            BigDecimal prevCons,
            BigDecimal newCons,
            BigDecimal prevAvail,
            BigDecimal newAvail,
            BigDecimal delta,
            String currency,
            Long actorId,
            String reason) {

        CampaignBudgetAuditLogEntity audit = CampaignBudgetAuditLogEntity.builder()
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

        auditLogRepository.save(audit);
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

            eventPublisher.publish(event);
        } catch (Exception ex) {
            log.warn("Failed to publish domain event {}: {}", eventType, ex.getMessage());
        }
    }

    private CampaignBudgetDto toBudgetDto(CampaignReferralBudgetEntity entity) {
        return CampaignBudgetDto.builder()
                .id(entity.getId())
                .budgetCode(entity.getBudgetCode())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .currency(entity.getCurrency())
                .allocatedBudget(entity.getAllocatedBudget())
                .reservedAmount(entity.getReservedAmount())
                .consumedAmount(entity.getConsumedAmount())
                .availableBudget(entity.getAvailableBudget())
                .status(entity.getStatus())
                .isExhausted(entity.isExhausted())
                .exhaustedAt(entity.getExhaustedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CampaignBudgetAllocationDto toAllocationDto(CampaignBudgetAllocationEntity entity) {
        return CampaignBudgetAllocationDto.builder()
                .id(entity.getId())
                .allocationReference(entity.getAllocationReference())
                .budgetId(entity.getBudget().getId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .allocationType(entity.getAllocationType())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .previousAllocatedBudget(entity.getPreviousAllocatedBudget())
                .newAllocatedBudget(entity.getNewAllocatedBudget())
                .idempotencyKey(entity.getIdempotencyKey())
                .notes(entity.getNotes())
                .allocatedByUserId(entity.getAllocatedByUserId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private CampaignBountyReservationDto toReservationDto(CampaignBountyReservationEntity entity) {
        return CampaignBountyReservationDto.builder()
                .id(entity.getId())
                .reservationReference(entity.getReservationReference())
                .budgetId(entity.getBudget() != null ? entity.getBudget().getId() : null)
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .referralId(entity.getReferralId())
                .applicationId(entity.getApplicationId())
                .rewardObligationReference(entity.getRewardObligationReference())
                .reservedAmount(entity.getReservedAmount())
                .consumedAmount(entity.getConsumedAmount())
                .remainingReservedAmount(entity.getRemainingReservedAmount())
                .currency(entity.getCurrency())
                .status(entity.getStatus())
                .isPartiallyConsumed(entity.isPartiallyConsumed())
                .lastConsumptionReference(entity.getLastConsumptionReference())
                .idempotencyKey(entity.getIdempotencyKey())
                .holdExpiresAt(entity.getHoldExpiresAt())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .consumedAt(entity.getConsumedAt())
                .cancelledAt(entity.getCancelledAt())
                .cancellationReason(entity.getCancellationReason())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private CampaignBudgetAuditLogDto toAuditLogDto(CampaignBudgetAuditLogEntity entity) {
        return CampaignBudgetAuditLogDto.builder()
                .auditUuid(entity.getAuditUuid())
                .budgetId(entity.getBudgetId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .reservationId(entity.getReservationId())
                .actionType(entity.getActionType())
                .previousAllocated(entity.getPreviousAllocated())
                .newAllocated(entity.getNewAllocated())
                .previousReserved(entity.getPreviousReserved())
                .newReserved(entity.getNewReserved())
                .previousConsumed(entity.getPreviousConsumed())
                .newConsumed(entity.getNewConsumed())
                .previousAvailable(entity.getPreviousAvailable())
                .newAvailable(entity.getNewAvailable())
                .deltaAmount(entity.getDeltaAmount())
                .currency(entity.getCurrency())
                .actorId(entity.getActorId())
                .reason(entity.getReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

