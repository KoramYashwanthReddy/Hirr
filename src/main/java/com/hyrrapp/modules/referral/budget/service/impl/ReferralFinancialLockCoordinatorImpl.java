package com.hyrrapp.modules.referral.budget.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.referral.budget.concurrency.ReferralConcurrencyConflictRegistry;
import com.hyrrapp.modules.referral.budget.dto.LockedBudgetAndReservation;
import com.hyrrapp.modules.referral.budget.dto.LockedFinancialHierarchy;
import com.hyrrapp.modules.referral.budget.dto.LockedFundingAndBudget;
import com.hyrrapp.modules.referral.budget.entity.CampaignBountyReservationEntity;
import com.hyrrapp.modules.referral.budget.entity.CampaignReferralBudgetEntity;
import com.hyrrapp.modules.referral.budget.repository.CampaignBountyReservationRepository;
import com.hyrrapp.modules.referral.budget.repository.CampaignReferralBudgetRepository;
import com.hyrrapp.modules.referral.budget.service.ReferralFinancialLockCoordinator;
import com.hyrrapp.modules.referral.funding.entity.CompanyReferralFundingAccountEntity;
import com.hyrrapp.modules.referral.funding.repository.CompanyReferralFundingAccountRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralFinancialLockCoordinatorImpl implements ReferralFinancialLockCoordinator {

    private final CompanyReferralFundingAccountRepository fundingAccountRepository;
    private final CampaignReferralBudgetRepository budgetRepository;
    private final CampaignBountyReservationRepository reservationRepository;
    private final ReferralConcurrencyConflictRegistry conflictRegistry;

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CompanyReferralFundingAccountEntity lockCompanyFundingAccount(Long companyId, String currency) {
        log.debug("[Module 49 Lock Order] [Level 1] Locking Company Funding Account: companyId={}, currency={}", companyId, currency);
        CompanyReferralFundingAccountEntity account = fundingAccountRepository.findWithLockByCompanyIdAndCurrency(companyId, currency)
                .orElseThrow(() -> new ResourceNotFoundException("Funding account not found for company " + companyId + " and currency " + currency));
        conflictRegistry.recordPessimisticLock("COMPANY_FUNDING_ACCOUNT", "companyId=" + companyId + ";currency=" + currency);
        return account;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CampaignReferralBudgetEntity lockCampaignBudget(Long companyId, Long campaignId) {
        log.debug("[Module 49 Lock Order] [Level 2] Locking Campaign Budget: companyId={}, campaignId={}", companyId, campaignId);
        CampaignReferralBudgetEntity budget = budgetRepository.findWithLockByCompanyIdAndCampaignId(companyId, campaignId)
                .orElseThrow(() -> new ResourceNotFoundException("No budget found for campaign " + campaignId));
        conflictRegistry.recordPessimisticLock("CAMPAIGN_REFERRAL_BUDGET", "companyId=" + companyId + ";campaignId=" + campaignId);
        return budget;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public CampaignBountyReservationEntity lockReservation(Long companyId, Long campaignId, String reservationReference) {
        log.debug("[Module 49 Lock Order] [Level 3] Locking Reservation: ref={}", reservationReference);
        CampaignBountyReservationEntity reservation = reservationRepository.findWithLockByReservationReference(reservationReference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with reference: " + reservationReference));

        if (!Objects.equals(reservation.getCompanyId(), companyId) || !Objects.equals(reservation.getCampaignId(), campaignId)) {
            throw new AccessDeniedException("Reservation does not belong to specified company and campaign");
        }

        conflictRegistry.recordPessimisticLock("CAMPAIGN_BOUNTY_RESERVATION", reservationReference);
        return reservation;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public LockedBudgetAndReservation lockBudgetAndReservation(Long companyId, Long campaignId, String reservationReference) {
        // Enforce deterministic order: Level 2 (Budget) -> Level 3 (Reservation)
        CampaignReferralBudgetEntity budget = lockCampaignBudget(companyId, campaignId);
        CampaignBountyReservationEntity reservation = lockReservation(companyId, campaignId, reservationReference);

        return new LockedBudgetAndReservation(budget, reservation);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public LockedFundingAndBudget lockFundingAndBudget(Long companyId, Long campaignId, String currency) {
        // Enforce deterministic order: Level 1 (Funding Account) -> Level 2 (Budget)
        CompanyReferralFundingAccountEntity fundingAccount = lockCompanyFundingAccount(companyId, currency);
        CampaignReferralBudgetEntity budget = lockCampaignBudget(companyId, campaignId);

        return new LockedFundingAndBudget(fundingAccount, budget);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public LockedFinancialHierarchy lockFundingBudgetAndReservation(Long companyId, Long campaignId, String currency, String reservationReference) {
        // Enforce deterministic order: Level 1 (Funding Account) -> Level 2 (Budget) -> Level 3 (Reservation)
        CompanyReferralFundingAccountEntity fundingAccount = lockCompanyFundingAccount(companyId, currency);
        CampaignReferralBudgetEntity budget = lockCampaignBudget(companyId, campaignId);
        CampaignBountyReservationEntity reservation = lockReservation(companyId, campaignId, reservationReference);

        return new LockedFinancialHierarchy(fundingAccount, budget, reservation);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public List<CampaignReferralBudgetEntity> lockCampaignBudgetsInOrder(Long companyId, List<Long> campaignIds) {
        if (campaignIds == null || campaignIds.isEmpty()) {
            return List.of();
        }

        // Sort by stable key ascending (PK ASC) to eliminate deadlocks across multiple budgets
        List<Long> sortedIds = campaignIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        List<CampaignReferralBudgetEntity> lockedBudgets = new ArrayList<>();
        for (Long campaignId : sortedIds) {
            lockedBudgets.add(lockCampaignBudget(companyId, campaignId));
        }

        return lockedBudgets;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRED)
    public List<CampaignBountyReservationEntity> lockReservationsInOrder(Long companyId, List<Long> reservationIds) {
        if (reservationIds == null || reservationIds.isEmpty()) {
            return List.of();
        }

        // Sort by stable key ascending (PK ASC) to eliminate deadlocks across multiple reservations
        List<Long> sortedIds = reservationIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        List<CampaignBountyReservationEntity> lockedReservations = new ArrayList<>();
        for (Long resId : sortedIds) {
            CampaignBountyReservationEntity res = reservationRepository.findWithLockById(resId)
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found with id: " + resId));
            if (!Objects.equals(res.getCompanyId(), companyId)) {
                throw new AccessDeniedException("Reservation does not belong to specified company: " + companyId);
            }
            conflictRegistry.recordPessimisticLock("CAMPAIGN_BOUNTY_RESERVATION", "id=" + resId);
            lockedReservations.add(res);
        }

        return lockedReservations;
    }
}

