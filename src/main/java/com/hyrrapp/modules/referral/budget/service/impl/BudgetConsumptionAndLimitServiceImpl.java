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
import com.hyrrapp.modules.referral.budget.exception.FinancialLimitExceededException;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.LockedBudgetAndReservation;
import com.hyrrapp.modules.referral.budget.exception.FinancialLockEngagedException;
import com.hyrrapp.modules.referral.budget.repository.*;
import com.hyrrapp.modules.referral.budget.service.BudgetConsumptionAndLimitService;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.currency.service.CurrencyPrecisionService;
import com.hyrrapp.modules.referral.ledger.dto.PostClassifiedTransactionRequest;
import com.hyrrapp.modules.referral.ledger.service.ReferralLedgerService;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BudgetConsumptionAndLimitServiceImpl implements BudgetConsumptionAndLimitService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final ReferralBudgetConsumptionRecordRepository consumptionRecordRepository;
    private final ReferralFinancialLimitRepository financialLimitRepository;
    private final CampaignBudgetAuditLogRepository auditLogRepository;
    private final CurrencyPrecisionService currencyPrecisionService;
    private final DomainEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

    @Autowired(required = false)
    private ReferralFinancialLockCoordinator lockCoordinator;

    @Autowired(required = false)
    private ReferralConcurrencyConflictRegistry conflictRegistry;

    @Autowired(required = false)
    private ReferralLedgerService ledgerService;

    public void setLockCoordinator(ReferralFinancialLockCoordinator lockCoordinator) {
        this.lockCoordinator = lockCoordinator;
    }

    public void setConflictRegistry(ReferralConcurrencyConflictRegistry conflictRegistry) {
        this.conflictRegistry = conflictRegistry;
    }

    public void setLedgerService(ReferralLedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBountyReservationDto consumeReservation(Long companyId, Long campaignId, String reservationReference,
                                                          ConsumeBountyReservationRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        // 1. Idempotency Key check: if already processed under this idempotency key, return existing state
        if (request.getIdempotencyKey() != null && !request.getIdempotencyKey().isBlank()) {
            Optional<ReferralBudgetConsumptionRecordEntity> existingRecord =
                    consumptionRecordRepository.findByIdempotencyKey(request.getIdempotencyKey().trim());
            if (existingRecord.isPresent()) {
                log.info("Idempotent consumption hit for key: {}", request.getIdempotencyKey());
                if (conflictRegistry != null) {
                    conflictRegistry.recordIdempotencyReplay(request.getIdempotencyKey().trim(), "Idempotent consumption hit");
                }
                CampaignBountyReservationEntity existingRes = existingRecord.get().getReservation();
                return toReservationDto(existingRes);
            }
        }

        // 2. Lock resources in deterministic order (Budget Level 2 -> Reservation Level 3)
        CampaignReferralBudgetEntity budget = null;
        CampaignBountyReservationEntity reservation;

        if (lockCoordinator != null) {
            LockedBudgetAndReservation locked = lockCoordinator.lockBudgetAndReservation(companyId, campaignId, reservationReference);
            budget = locked.budget();
            reservation = locked.reservation();
        } else {
            reservation = reservationRepository.findWithLockByReservationReference(reservationReference.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with reference: " + reservationReference));

            if (!reservation.getCompanyId().equals(companyId) || !reservation.getCampaignId().equals(campaignId)) {
                throw new AccessDeniedException("Reservation does not belong to specified company and campaign");
            }
        }

        // Check if already fully consumed
        if (reservation.getStatus() == BountyReservationStatus.CONSUMED) {
            log.warn("Reservation {} is already fully consumed.", reservationReference);
            if (conflictRegistry != null) {
                conflictRegistry.recordIdempotencyReplay(reservationReference, "Reservation already consumed");
            }
            return toReservationDto(reservation);
        }

        if (reservation.getStatus() != BountyReservationStatus.RESERVED && reservation.getStatus() != BountyReservationStatus.PARTIALLY_CONSUMED) {
            if (conflictRegistry != null) {
                conflictRegistry.recordConcurrentTransitionBlocked("CAMPAIGN_BOUNTY_RESERVATION", reservationReference,
                        "Reservation cannot be consumed in status: " + reservation.getStatus());
            }
            throw new BadRequestException("Reservation cannot be consumed in status: " + reservation.getStatus());
        }

        // 3. Enforce financial locks
        checkFinancialLock(companyId, campaignId);

        // 4. Determine amount to consume
        BigDecimal amountToConsume;
        if (request.getAmount() != null) {
            amountToConsume = currencyPrecisionService.roundToCurrencyPrecision(request.getAmount(), reservation.getCurrency(), RoundingMode.HALF_UP);
        } else {
            amountToConsume = reservation.getRemainingReservedAmount();
        }

        if (amountToConsume.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Consumption amount must be strictly greater than zero");
        }

        if (amountToConsume.compareTo(reservation.getRemainingReservedAmount()) > 0) {
            throw new BadRequestException(String.format("Requested consumption amount (%s %s) exceeds remaining reserved balance (%s %s)",
                    amountToConsume, reservation.getCurrency(), reservation.getRemainingReservedAmount(), reservation.getCurrency()));
        }

        // 5. Enforce monthly spend cap
        applySpendToMonthlyLimit(companyId, campaignId, reservation.getCurrency(), amountToConsume);

        // 6. Campaign budget is already locked in deterministic order (or lazily locked in fallback mode)
        if (budget == null) {
            Long budgetId = reservation.getBudget() != null ? reservation.getBudget().getId() : 1L;
            budget = budgetRepository.findWithLockById(budgetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Associated campaign budget not found"));
        }

        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();

        // Deduct from reserved, add to consumed (preserves available_budget math check)
        budget.consumeReservation(amountToConsume);
        budget.setUpdatedByUserId(actorId);

        BigDecimal prevResConsumed = reservation.getConsumedAmount() != null ? reservation.getConsumedAmount() : BigDecimal.ZERO;
        BigDecimal newResConsumed = prevResConsumed.add(amountToConsume);
        BigDecimal newRemainingReserved = reservation.getRemainingReservedAmount().subtract(amountToConsume);

        reservation.setConsumedAmount(newResConsumed);
        reservation.setRemainingReservedAmount(newRemainingReserved);

        String consumptionRef = "CONS-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        reservation.setLastConsumptionReference(consumptionRef);

        boolean releaseRemainder = Boolean.TRUE.equals(request.getReleaseRemaining()) && newRemainingReserved.compareTo(BigDecimal.ZERO) > 0;
        if (releaseRemainder) {
            // Return unconsumed remainder to available campaign budget
            budget.releaseReservation(newRemainingReserved);
            reservation.setRemainingReservedAmount(BigDecimal.ZERO);
            reservation.setStatus(BountyReservationStatus.CONSUMED);
            reservation.setReleasedAt(LocalDateTime.now());
            reservation.setReleaseReason("Remaining reserved amount auto-released during final consumption");
        } else if (newRemainingReserved.compareTo(BigDecimal.ZERO) == 0) {
            reservation.setStatus(BountyReservationStatus.CONSUMED);
            reservation.setConsumedAt(LocalDateTime.now());
        } else {
            reservation.setStatus(BountyReservationStatus.PARTIALLY_CONSUMED);
            reservation.setIsPartiallyConsumed(true);
            if (reservation.getConsumedAt() == null) {
                reservation.setConsumedAt(LocalDateTime.now());
            }
        }

        CampaignReferralBudgetEntity savedBudget = budgetRepository.save(budget);
        CampaignBountyReservationEntity savedReservation = reservationRepository.save(reservation);

        // 7. Create Consumption Record
        ReferralBudgetConsumptionRecordEntity consumptionRecord = ReferralBudgetConsumptionRecordEntity.builder()
                .consumptionReference(consumptionRef)
                .reservation(savedReservation)
                .budget(savedBudget)
                .companyId(companyId)
                .campaignId(campaignId)
                .rewardObligationReference(savedReservation.getRewardObligationReference())
                .consumedAmount(amountToConsume)
                .remainingReservedAfter(savedReservation.getRemainingReservedAmount())
                .currency(savedReservation.getCurrency())
                .payoutReference(request.getPayoutReference())
                .idempotencyKey(request.getIdempotencyKey() != null ? request.getIdempotencyKey().trim() : null)
                .isPartial(savedReservation.isPartiallyConsumed())
                .notes(request.getNotes() != null ? request.getNotes() : "Bounty reward obligation consumption")
                .consumedByUserId(actorId)
                .build();
        consumptionRecordRepository.save(consumptionRecord);

        // 8. Record audit log
        recordBudgetAuditLog(
                savedBudget,
                savedReservation.getId(),
                savedReservation.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED ? "BOUNTY_RESERVATION_PARTIALLY_CONSUMED" : "BOUNTY_RESERVATION_CONSUMED",
                prevAllocated,
                savedBudget.getAllocatedBudget(),
                prevReserved,
                savedBudget.getReservedAmount(),
                prevConsumed,
                savedBudget.getConsumedAmount(),
                prevAvailable,
                savedBudget.getAvailableBudget(),
                amountToConsume,
                savedReservation.getCurrency(),
                actorId,
                "Consumed via " + consumptionRef + (request.getPayoutReference() != null ? " for payout " + request.getPayoutReference() : "")
        );

        // 9. Publish Domain Event
        EventType eventType = savedReservation.getStatus() == BountyReservationStatus.PARTIALLY_CONSUMED
                ? EventType.BOUNTY_RESERVATION_PARTIALLY_CONSUMED
                : EventType.BOUNTY_RESERVATION_CONSUMED;

        publishDomainEvent(eventType, savedReservation.getId(), companyId, actorId, Map.of(
                "reservationReference", reservationReference,
                "consumptionReference", consumptionRef,
                "campaignId", campaignId,
                "amountConsumed", amountToConsume,
                "remainingReservedAmount", savedReservation.getRemainingReservedAmount(),
                "currency", savedReservation.getCurrency(),
                "status", savedReservation.getStatus().name()
        ));

        // Module 48 Ledger Integration
        if (ledgerService != null) {
            try {
                PostClassifiedTransactionRequest ledgerRequest = PostClassifiedTransactionRequest.builder()
                        .companyId(companyId)
                        .classificationCode("BOUNTY_CONSUMPTION")
                        .sourceModule("BUDGET_CONSUMPTION")
                        .sourceEventReference(consumptionRef)
                        .idempotencyKey("LEDGER-CONS-" + consumptionRef)
                        .amount(amountToConsume)
                        .currency(savedReservation.getCurrency())
                        .description("Bounty consumption for reservation " + reservationReference)
                        .build();
                ledgerService.postClassifiedTransaction(ledgerRequest, actorId);
            } catch (Exception ex) {
                log.warn("Ledger posting bypassed or non-fatal for consumption {}: {}", consumptionRef, ex.getMessage());
            }
        }

        return toReservationDto(savedReservation);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public CampaignBountyReservationDto releaseReservation(Long companyId, Long campaignId, String reservationReference,
                                                          ReleaseBountyReservationRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        // Lock resources in deterministic order (Budget Level 2 -> Reservation Level 3)
        CampaignReferralBudgetEntity budget = null;
        CampaignBountyReservationEntity reservation;

        if (lockCoordinator != null) {
            LockedBudgetAndReservation locked = lockCoordinator.lockBudgetAndReservation(companyId, campaignId, reservationReference);
            budget = locked.budget();
            reservation = locked.reservation();
        } else {
            reservation = reservationRepository.findWithLockByReservationReference(reservationReference.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with reference: " + reservationReference));

            if (!reservation.getCompanyId().equals(companyId) || !reservation.getCampaignId().equals(campaignId)) {
                throw new AccessDeniedException("Reservation does not belong to specified company and campaign");
            }
        }

        if (reservation.getStatus() == BountyReservationStatus.RELEASED) {
            log.warn("Reservation {} is already released. Returning idempotently.", reservationReference);
            if (conflictRegistry != null) {
                conflictRegistry.recordIdempotencyReplay(reservationReference, "Reservation already released");
            }
            return toReservationDto(reservation);
        }

        if (reservation.getStatus() != BountyReservationStatus.RESERVED && reservation.getStatus() != BountyReservationStatus.PARTIALLY_CONSUMED) {
            if (conflictRegistry != null) {
                conflictRegistry.recordConcurrentTransitionBlocked("CAMPAIGN_BOUNTY_RESERVATION", reservationReference,
                        "Reservation cannot be released in status: " + reservation.getStatus());
            }
            throw new BadRequestException("Reservation cannot be released in status: " + reservation.getStatus());
        }

        BigDecimal amountToRelease;
        if (request.getAmount() != null) {
            amountToRelease = currencyPrecisionService.roundToCurrencyPrecision(request.getAmount(), reservation.getCurrency(), RoundingMode.HALF_UP);
        } else {
            amountToRelease = reservation.getRemainingReservedAmount();
        }

        if (amountToRelease.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Release amount must be strictly greater than zero");
        }

        if (amountToRelease.compareTo(reservation.getRemainingReservedAmount()) > 0) {
            throw new BadRequestException(String.format("Requested release amount (%s %s) exceeds remaining reserved balance (%s %s)",
                    amountToRelease, reservation.getCurrency(), reservation.getRemainingReservedAmount(), reservation.getCurrency()));
        }

        if (budget == null) {
            Long budgetId = reservation.getBudget() != null ? reservation.getBudget().getId() : 1L;
            budget = budgetRepository.findWithLockById(budgetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Associated budget not found"));
        }

        // Release reservation back to available campaign budget (already locked)
        BigDecimal prevAllocated = budget.getAllocatedBudget();
        BigDecimal prevReserved = budget.getReservedAmount();
        BigDecimal prevConsumed = budget.getConsumedAmount();
        BigDecimal prevAvailable = budget.getAvailableBudget();

        // Release reservation back to available campaign budget
        budget.releaseReservation(amountToRelease);
        budget.setUpdatedByUserId(actorId);
        CampaignReferralBudgetEntity savedBudget = budgetRepository.save(budget);

        BigDecimal newRemainingReserved = reservation.getRemainingReservedAmount().subtract(amountToRelease);
        reservation.setRemainingReservedAmount(newRemainingReserved);

        if (newRemainingReserved.compareTo(BigDecimal.ZERO) == 0) {
            reservation.setStatus(reservation.isPartiallyConsumed() ? BountyReservationStatus.CONSUMED : BountyReservationStatus.RELEASED);
            reservation.setReleasedAt(LocalDateTime.now());
            reservation.setReleaseReason(request.getReleaseReason());
        }

        CampaignBountyReservationEntity savedReservation = reservationRepository.save(reservation);

        recordBudgetAuditLog(
                savedBudget,
                savedReservation.getId(),
                "BOUNTY_RESERVATION_RELEASED",
                prevAllocated,
                savedBudget.getAllocatedBudget(),
                prevReserved,
                savedBudget.getReservedAmount(),
                prevConsumed,
                savedBudget.getConsumedAmount(),
                prevAvailable,
                savedBudget.getAvailableBudget(),
                amountToRelease,
                savedReservation.getCurrency(),
                actorId,
                request.getReleaseReason() != null ? request.getReleaseReason() : "Reservation funds released"
        );

        publishDomainEvent(EventType.BOUNTY_RESERVATION_RELEASED, savedReservation.getId(), companyId, actorId, Map.of(
                "reservationReference", reservationReference,
                "campaignId", campaignId,
                "amountReleased", amountToRelease,
                "remainingReservedAmount", savedReservation.getRemainingReservedAmount(),
                "currency", savedReservation.getCurrency(),
                "releaseReason", request.getReleaseReason() != null ? request.getReleaseReason() : ""
        ));

        return toReservationDto(savedReservation);
    }

    @Override
    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ExpiredReservationsSummaryDto expireStaleReservations(Long companyId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        List<CampaignBountyReservationEntity> expiredList = reservationRepository.findExpiredActiveReservations(companyId, LocalDateTime.now());
        BigDecimal totalReleased = BigDecimal.ZERO;
        List<String> refs = new ArrayList<>();
        String currency = "USD";

        for (CampaignBountyReservationEntity res : expiredList) {
            currency = res.getCurrency();
            BigDecimal unconsumed = res.getRemainingReservedAmount();
            if (unconsumed.compareTo(BigDecimal.ZERO) > 0) {
                CampaignReferralBudgetEntity budget = budgetRepository.findWithLockById(res.getBudget().getId())
                        .orElse(null);
                if (budget != null) {
                    budget.releaseReservation(unconsumed);
                    budget.setUpdatedByUserId(actorId);
                    budgetRepository.save(budget);
                }
                totalReleased = totalReleased.add(unconsumed);
            }
            res.setStatus(BountyReservationStatus.EXPIRED);
            res.setRemainingReservedAmount(BigDecimal.ZERO);
            res.setReleasedAt(LocalDateTime.now());
            res.setReleaseReason("Automatic expiration: reservation hold duration exceeded");
            reservationRepository.save(res);
            refs.add(res.getReservationReference());

            publishDomainEvent(EventType.RESERVATION_EXPIRED, res.getId(), companyId, actorId, Map.of(
                    "reservationReference", res.getReservationReference(),
                    "campaignId", res.getCampaignId(),
                    "releasedAmount", unconsumed,
                    "currency", res.getCurrency()
            ));
        }

        return ExpiredReservationsSummaryDto.builder()
                .expiredCount(expiredList.size())
                .totalAmountReleased(totalReleased)
                .currency(currency)
                .expiredReservationReferences(refs)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public void checkAndEnforceReservationLimits(Long companyId, Long campaignId, BigDecimal amount, String currency) {
        // Find company limit
        Optional<ReferralFinancialLimitEntity> compLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId);
        if (compLimitOpt.isPresent()) {
            enforceLimitInternal(compLimitOpt.get(), amount, currency);
        }

        // Find campaign override limit if exists
        if (campaignId != null) {
            Optional<ReferralFinancialLimitEntity> campLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId);
            if (campLimitOpt.isPresent()) {
                enforceLimitInternal(campLimitOpt.get(), amount, currency);
            }
        }
    }

    private void enforceLimitInternal(ReferralFinancialLimitEntity limit, BigDecimal amount, String currency) {
        if (limit.isFinancialLocked()) {
            throw new FinancialLockEngagedException(limit.getCompanyId(), limit.getCampaignId(), limit.getFinancialLockReason());
        }

        if (limit.getMaxIndividualReservation() != null && amount.compareTo(limit.getMaxIndividualReservation()) > 0) {
            throw new FinancialLimitExceededException(
                    "MAX_INDIVIDUAL_RESERVATION",
                    amount,
                    limit.getMaxIndividualReservation(),
                    currency,
                    String.format("Reservation amount %s %s exceeds maximum permitted individual reservation limit of %s %s",
                            amount, currency, limit.getMaxIndividualReservation(), currency)
            );
        }

        if (limit.getMaxOutstandingReservationsAmount() != null) {
            BigDecimal currentActive = reservationRepository.sumActiveReservedAmountByCompanyId(limit.getCompanyId(), currency);
            if (currentActive == null) {
                currentActive = BigDecimal.ZERO;
            }
            if (currentActive.add(amount).compareTo(limit.getMaxOutstandingReservationsAmount()) > 0) {
                throw new FinancialLimitExceededException(
                        "MAX_OUTSTANDING_RESERVATIONS",
                        currentActive.add(amount),
                        limit.getMaxOutstandingReservationsAmount(),
                        currency,
                        String.format("Total outstanding reservations %s %s with new reservation would exceed maximum allowed limit of %s %s",
                                currentActive.add(amount), currency, limit.getMaxOutstandingReservationsAmount(), currency)
                );
            }
        }
    }

    private void checkFinancialLock(Long companyId, Long campaignId) {
        Optional<ReferralFinancialLimitEntity> compLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId);
        if (compLimitOpt.isPresent() && compLimitOpt.get().isFinancialLocked()) {
            throw new FinancialLockEngagedException(companyId, null, compLimitOpt.get().getFinancialLockReason());
        }
        if (campaignId != null) {
            Optional<ReferralFinancialLimitEntity> campLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId);
            if (campLimitOpt.isPresent() && campLimitOpt.get().isFinancialLocked()) {
                throw new FinancialLockEngagedException(companyId, campaignId, campLimitOpt.get().getFinancialLockReason());
            }
        }
    }

    private void applySpendToMonthlyLimit(Long companyId, Long campaignId, String currency, BigDecimal amount) {
        Optional<ReferralFinancialLimitEntity> compLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId);
        if (compLimitOpt.isPresent()) {
            ReferralFinancialLimitEntity limit = compLimitOpt.get();
            rollSpendPeriodIfNeeded(limit);
            if (limit.getMaxMonthlySpend() != null) {
                BigDecimal projected = limit.getCurrentMonthlySpend().add(amount);
                if (projected.compareTo(limit.getMaxMonthlySpend()) > 0) {
                    throw new FinancialLimitExceededException(
                            "MAX_MONTHLY_SPEND",
                            projected,
                            limit.getMaxMonthlySpend(),
                            currency,
                            String.format("Monthly spend %s %s with this consumption would exceed monthly spend limit of %s %s",
                                    projected, currency, limit.getMaxMonthlySpend(), currency)
                    );
                }
            }
            limit.setCurrentMonthlySpend(limit.getCurrentMonthlySpend().add(amount));
            financialLimitRepository.save(limit);
        }

        if (campaignId != null) {
            Optional<ReferralFinancialLimitEntity> campLimitOpt = financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId);
            if (campLimitOpt.isPresent()) {
                ReferralFinancialLimitEntity limit = campLimitOpt.get();
                rollSpendPeriodIfNeeded(limit);
                if (limit.getMaxMonthlySpend() != null) {
                    BigDecimal projected = limit.getCurrentMonthlySpend().add(amount);
                    if (projected.compareTo(limit.getMaxMonthlySpend()) > 0) {
                        throw new FinancialLimitExceededException(
                                "MAX_MONTHLY_SPEND",
                                projected,
                                limit.getMaxMonthlySpend(),
                                currency,
                                String.format("Monthly campaign spend %s %s with this consumption would exceed campaign monthly spend limit of %s %s",
                                        projected, currency, limit.getMaxMonthlySpend(), currency)
                        );
                    }
                }
                limit.setCurrentMonthlySpend(limit.getCurrentMonthlySpend().add(amount));
                financialLimitRepository.save(limit);
            }
        }
    }

    private void rollSpendPeriodIfNeeded(ReferralFinancialLimitEntity limit) {
        LocalDate now = LocalDate.now();
        if (limit.getSpendPeriodStart() == null || now.isAfter(limit.getSpendPeriodStart().plusDays(30))) {
            limit.setSpendPeriodStart(now);
            limit.setCurrentMonthlySpend(BigDecimal.ZERO);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralFinancialLimitsDto getFinancialLimits(Long companyId, Long campaignId, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralFinancialLimitEntity entity;
        if (campaignId != null) {
            entity = financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                    .or(() -> financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId))
                    .orElseGet(() -> createDefaultLimit(companyId, campaignId, "USD"));
        } else {
            entity = financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId)
                    .orElseGet(() -> createDefaultLimit(companyId, null, "USD"));
        }
        return toLimitDto(entity);
    }

    @Override
    @Transactional
    public ReferralFinancialLimitsDto configureFinancialLimits(Long companyId, Long campaignId, ConfigureFinancialLimitsRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        ReferralFinancialLimitEntity entity = (campaignId != null
                ? financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                : financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId))
                .orElseGet(() -> createDefaultLimit(companyId, campaignId, request.getCurrency()));

        if (request.getCurrency() != null && !request.getCurrency().isBlank()) {
            entity.setCurrency(request.getCurrency().trim().toUpperCase());
        }
        entity.setMaxMonthlySpend(request.getMaxMonthlySpend());
        entity.setMaxIndividualReservation(request.getMaxIndividualReservation());
        entity.setMaxOutstandingReservationsAmount(request.getMaxOutstandingReservationsAmount());

        ReferralFinancialLimitEntity saved = financialLimitRepository.save(entity);
        return toLimitDto(saved);
    }

    @Override
    @Transactional
    public ReferralFinancialLimitsDto setFinancialLock(Long companyId, Long campaignId, FinancialLockRequest request, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Long actorId = resolveUserId(authentication);

        ReferralFinancialLimitEntity entity = (campaignId != null
                ? financialLimitRepository.findByCompanyIdAndCampaignId(companyId, campaignId)
                : financialLimitRepository.findByCompanyIdAndCampaignIdIsNull(companyId))
                .orElseGet(() -> createDefaultLimit(companyId, campaignId, "USD"));

        entity.setFinancialLocked(Boolean.TRUE.equals(request.getLocked()));
        if (Boolean.TRUE.equals(request.getLocked())) {
            entity.setFinancialLockReason(request.getReason() != null ? request.getReason() : "Financial lock engaged by admin");
            entity.setFinancialLockedAt(LocalDateTime.now());
            entity.setLockedByUserId(actorId);

            publishDomainEvent(EventType.FINANCIAL_LOCK_ENGAGED, entity.getId(), companyId, actorId, Map.of(
                    "companyId", companyId,
                    "campaignId", campaignId != null ? campaignId : "ALL",
                    "reason", entity.getFinancialLockReason()
            ));
        } else {
            entity.setFinancialLockReason(null);
            entity.setFinancialLockedAt(null);
            entity.setLockedByUserId(null);

            publishDomainEvent(EventType.FINANCIAL_LOCK_RELEASED, entity.getId(), companyId, actorId, Map.of(
                    "companyId", companyId,
                    "campaignId", campaignId != null ? campaignId : "ALL"
            ));
        }

        ReferralFinancialLimitEntity saved = financialLimitRepository.save(entity);
        return toLimitDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralBudgetConsumptionDto> getConsumptions(Long companyId, Long campaignId, Pageable pageable, Authentication authentication) {
        validateCompanyAccess(companyId, authentication);
        Page<ReferralBudgetConsumptionRecordEntity> page;
        if (campaignId != null) {
            page = consumptionRecordRepository.findByCompanyIdAndCampaignId(companyId, campaignId, pageable);
        } else {
            page = consumptionRecordRepository.findByCompanyId(companyId, pageable);
        }
        return page.map(this::toConsumptionDto);
    }

    private ReferralFinancialLimitEntity createDefaultLimit(Long companyId, Long campaignId, String currency) {
        return ReferralFinancialLimitEntity.builder()
                .companyId(companyId)
                .campaignId(campaignId)
                .currency(currency != null ? currency.toUpperCase() : "USD")
                .currentMonthlySpend(BigDecimal.ZERO)
                .spendPeriodStart(LocalDate.now())
                .isFinancialLocked(false)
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
                .orElseThrow(() -> new UnauthorizedException("User not found: " + authentication.getName()));

        Optional<CompanyMember> memberOpt = companyMemberRepository.findByCompanyIdAndUserId(companyId, user.getId());
        if (memberOpt.isEmpty() || memberOpt.get().getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("User is not an active member of company " + companyId);
        }

        CompanyRole role = memberOpt.get().getRole();
        if (role != CompanyRole.COMPANY_OWNER && role != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("User must have COMPANY_OWNER or COMPANY_ADMIN role within the company to manage referral budgets and limits");
        }
    }

    private Long resolveUserId(Authentication authentication) {
        if (authentication == null) return null;
        return userRepository.findByEmail(authentication.getName())
                .map(User::getId)
                .orElse(null);
    }

    private void recordBudgetAuditLog(CampaignReferralBudgetEntity budget, Long reservationId, String action,
                                      BigDecimal prevAlloc, BigDecimal newAlloc,
                                      BigDecimal prevRes, BigDecimal newRes,
                                      BigDecimal prevCons, BigDecimal newCons,
                                      BigDecimal prevAvail, BigDecimal newAvail,
                                      BigDecimal changeAmount, String currency,
                                      Long actorId, String reason) {
        CampaignBudgetAuditLogEntity auditLog = CampaignBudgetAuditLogEntity.builder()
                .auditUuid(UUID.randomUUID().toString())
                .budgetId(budget.getId())
                .reservationId(reservationId)
                .companyId(budget.getCompanyId())
                .campaignId(budget.getCampaignId())
                .actionType(action)
                .previousAllocated(prevAlloc)
                .newAllocated(newAlloc)
                .previousReserved(prevRes)
                .newReserved(newRes)
                .previousConsumed(prevCons)
                .newConsumed(newCons)
                .previousAvailable(prevAvail)
                .newAvailable(newAvail)
                .deltaAmount(changeAmount)
                .currency(currency)
                .actorId(actorId)
                .reason(reason)
                .build();
        auditLogRepository.save(auditLog);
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
                    .occurredAt(LocalDateTime.now())
                    .build();
            eventPublisher.publish(event);
        } catch (Exception e) {
            log.error("Failed to serialize or publish domain event {}: {}", eventType, e.getMessage(), e);
        }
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
                .consumedAt(entity.getConsumedAt())
                .releasedAt(entity.getReleasedAt())
                .releaseReason(entity.getReleaseReason())
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralBudgetConsumptionDto toConsumptionDto(ReferralBudgetConsumptionRecordEntity entity) {
        return ReferralBudgetConsumptionDto.builder()
                .id(entity.getId())
                .consumptionReference(entity.getConsumptionReference())
                .reservationId(entity.getReservation() != null ? entity.getReservation().getId() : null)
                .budgetId(entity.getBudget() != null ? entity.getBudget().getId() : null)
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .consumedAmount(entity.getConsumedAmount())
                .amountConsumed(entity.getConsumedAmount())
                .remainingReservedAfter(entity.getRemainingReservedAfter())
                .remainingReservedAmount(entity.getRemainingReservedAfter())
                .currency(entity.getCurrency())
                .payoutReference(entity.getPayoutReference())
                .isPartial(entity.getIsPartial())
                .notes(entity.getNotes())
                .consumptionReason(entity.getNotes())
                .idempotencyKey(entity.getIdempotencyKey())
                .consumedByUserId(entity.getConsumedByUserId())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ReferralFinancialLimitsDto toLimitDto(ReferralFinancialLimitEntity entity) {
        return ReferralFinancialLimitsDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .currency(entity.getCurrency())
                .maxMonthlySpend(entity.getMaxMonthlySpend())
                .currentMonthlySpend(entity.getCurrentMonthlySpend())
                .currentSpendPeriodStart(entity.getSpendPeriodStart() != null ? entity.getSpendPeriodStart().atStartOfDay() : null)
                .currentSpendPeriodEnd(entity.getSpendPeriodStart() != null ? entity.getSpendPeriodStart().plusDays(30).atStartOfDay() : null)
                .maxIndividualReservation(entity.getMaxIndividualReservation())
                .maxOutstandingReservationsAmount(entity.getMaxOutstandingReservationsAmount())
                .isFinancialLocked(entity.isFinancialLocked())
                .financialLockReason(entity.getFinancialLockReason())
                .financialLockedAt(entity.getFinancialLockedAt())
                .lockedByUserId(entity.getLockedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
