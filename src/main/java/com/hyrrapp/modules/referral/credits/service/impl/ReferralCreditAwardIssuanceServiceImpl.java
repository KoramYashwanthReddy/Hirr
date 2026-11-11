package com.hyrrapp.modules.referral.credits.service.impl;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.referral.credits.dto.*;
import com.hyrrapp.modules.referral.credits.entity.*;
import com.hyrrapp.modules.referral.credits.enums.*;
import com.hyrrapp.modules.referral.credits.repository.*;
import com.hyrrapp.modules.referral.credits.service.HirrCreditLedgerService;
import com.hyrrapp.modules.referral.credits.service.HirrCreditWalletService;
import com.hyrrapp.modules.referral.credits.service.ReferralCreditAwardIssuanceService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.lifecycle.model.ReferralLifecycleState;
import com.hyrrapp.modules.referral.model.ReferralCampaignStatus;
import com.hyrrapp.modules.referral.model.ReferralEligibilityStatus;
import com.hyrrapp.modules.referral.model.RewardMilestone;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReferralCreditAwardIssuanceServiceImpl implements ReferralCreditAwardIssuanceService {

    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final HirrCreditRewardPolicyRepository rewardPolicyRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditWalletService walletService;
    private final HirrCreditLedgerService ledgerService;
    private final HirrCreditDomainAuditLogRepository auditLogRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService> emergencyControlServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.referral.fraud.risk.ReferralFraudRiskEvaluationService> fraudRiskEvaluationServiceProvider;

    private static final Set<CompanyRole> PERMITTED_APPROVAL_ROLES = Set.of(
            CompanyRole.COMPANY_OWNER, CompanyRole.COMPANY_ADMIN
    );

    @Override
    @Transactional(readOnly = true)
    public ReferralAwardEligibilityResultDto evaluateEligibility(
            EvaluateReferralAwardEligibilityRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new ReferralDomainException("EvaluateReferralAwardEligibilityRequest cannot be null");
        }
        if (request.getReferralSubmissionId() == null) {
            throw new ReferralDomainException("referralSubmissionId is required");
        }
        if (request.getQualifyingMilestone() == null) {
            throw new ReferralDomainException("qualifyingMilestone is required");
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(request.getReferralSubmissionId())
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + request.getReferralSubmissionId()));

        verifyCompanyOrUserAccess(submission.getCompanyId(), submission.getReferrerUserId(), authentication);

        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        if (emergencyService != null) {
            emergencyService.assertOperationAllowed(
                    com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.REWARD_QUALIFICATION,
                    submission.getCampaignId()
            );
        }

        List<String> violations = new ArrayList<>();
        LocalDateTime evalTime = request.getEvaluationTimestamp() != null ? request.getEvaluationTimestamp() : LocalDateTime.now();
        String eligibilityType = (request.getSourceEligibilityType() != null && !request.getSourceEligibilityType().isBlank())
                ? request.getSourceEligibilityType().trim()
                : resolveDefaultEligibilityType(request.getQualifyingMilestone());

        // 1. Anti-self-referral validation
        if (submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(submission.getCandidateUserId())) {
            violations.add("ERR_SELF_REFERRAL_DISALLOWED: Referrer cannot earn Hirr Credits for referring themselves.");
        }

        // Module 100: Pre-issuance Intelligent Fraud Risk Evaluation
        com.hyrrapp.modules.referral.fraud.risk.ReferralRiskAssessmentResult riskAssessment = null;
        var fraudService = fraudRiskEvaluationServiceProvider != null ? fraudRiskEvaluationServiceProvider.getIfAvailable() : null;
        if (fraudService != null) {
            riskAssessment = fraudService.evaluateReferralRisk(submission);
            if (riskAssessment != null && riskAssessment.getRecommendation() == com.hyrrapp.modules.referral.fraud.risk.RiskRecommendation.REJECT_DISQUALIFIED) {
                violations.add("ERR_FRAUD_RISK_DISQUALIFIED: " + (riskAssessment.getSummaryRationale() != null ? riskAssessment.getSummaryRationale() : "High fraud risk detected"));
            }
        }

        // 2. Disqualification & Fraud Check
        if (submission.getEligibilityStatus() != null && submission.getEligibilityStatus() != ReferralEligibilityStatus.ELIGIBLE) {
            violations.add("ERR_REFERRAL_DISQUALIFIED: Referral submission has ineligible status: "
                    + submission.getEligibilityStatus()
                    + (submission.getDisqualificationReason() != null ? " (" + submission.getDisqualificationReason() + ")" : ""));
        } else if (submission.getLifecycleStatus() == ReferralLifecycleState.DISQUALIFIED) {
            violations.add("ERR_REFERRAL_DISQUALIFIED: Referral submission has been disqualified: "
                    + (submission.getDisqualificationReason() != null ? submission.getDisqualificationReason() : "Fraud/Abuse"));
        }

        // 3. Campaign Status Check
        ReferralCampaignEntity campaign = referralCampaignRepository.findById(submission.getCampaignId()).orElse(null);
        if (campaign == null) {
            violations.add("ERR_CAMPAIGN_NOT_FOUND: Parent referral campaign not found with id: " + submission.getCampaignId());
        } else if (campaign.getStatus() != ReferralCampaignStatus.ACTIVE) {
            violations.add("ERR_CAMPAIGN_INACTIVE: Parent referral campaign is not active (current: " + campaign.getStatus() + ")");
        }

        // 4. Lifecycle Milestone Qualification Check
        boolean milestoneReached = isMilestoneSatisfied(submission.getLifecycleStatus(), request.getQualifyingMilestone());
        if (!milestoneReached) {
            violations.add("ERR_QUALIFYING_MILESTONE_NOT_REACHED: Referral lifecycle status " + submission.getLifecycleStatus()
                    + " has not reached required milestone " + request.getQualifyingMilestone());
        }

        // 5. Duplicate Award Check
        Optional<ReferralCreditAwardRecordEntity> existingAward = creditAwardRepository
                .findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                        submission.getId(), request.getQualifyingMilestone(), eligibilityType
                );

        if (existingAward.isPresent()) {
            ReferralCreditAwardRecordEntity existing = existingAward.get();
            return ReferralAwardEligibilityResultDto.builder()
                    .referralSubmissionId(submission.getId())
                    .companyId(submission.getCompanyId())
                    .campaignId(submission.getCampaignId())
                    .jobId(submission.getJobId())
                    .referrerUserId(submission.getReferrerUserId())
                    .candidateUserId(submission.getCandidateUserId())
                    .qualifyingMilestone(request.getQualifyingMilestone())
                    .sourceEligibilityType(eligibilityType)
                    .eligibilityStatus(CreditAwardEligibilityStatus.ALREADY_ISSUED)
                    .eligible(false)
                    .requiresApproval(false)
                    .recommendedLifecycleState(existing.getLifecycleState())
                    .rewardUnitType(existing.getRewardUnitType())
                    .creditQuantity(existing.getCreditQuantity())
                    .retentionDays(existing.getRetentionDays())
                    .policyId(existing.getPolicyId())
                    .policyReference(existing.getPolicyReference())
                    .policyVersion(existing.getPolicyVersion())
                    .decisionCode("ERR_ALREADY_ISSUED")
                    .rationale("A credit reward has already been issued for this referral submission, milestone, and eligibility type.")
                    .ruleViolations(List.of("ERR_ALREADY_ISSUED: Duplicate award detected ref=" + existing.getCreditAwardReference()))
                    .existingCreditAwardReference(existing.getCreditAwardReference())
                    .existingLedgerTransactionReference(existing.getLedgerTransactionReference())
                    .evaluatedAt(evalTime)
                    .build();
        }

        // 6. Resolve Reward Policy and Credit Quantity
        HirrCreditRewardPolicyEntity policy = resolveApplicablePolicy(submission.getCompanyId(), submission.getCampaignId(), submission.getJobId(), request.getPolicyReference());
        BigDecimal creditQty = resolveCreditQuantity(policy, campaign, request.getQualifyingMilestone());
        int retentionDays = policy != null ? policy.getRetentionDays() : (request.getQualifyingMilestone() == RewardMilestone.CANDIDATE_HIRED ? 90 : 0);
        int expirationDays = policy != null ? policy.getExpirationDays() : 365;

        if (creditQty.compareTo(BigDecimal.ZERO) <= 0) {
            violations.add("ERR_INVALID_CREDIT_AMOUNT: Resolved reward credit quantity must be strictly greater than zero");
        }

        // 7. Determine Approval Requirement
        boolean requiresApproval = false;
        if (!violations.isEmpty()) {
            requiresApproval = false;
        } else {
            // Module 100: Hold reward for review/investigation if elevated risk signals detected
            if (riskAssessment != null &&
                    (riskAssessment.getRecommendation() == com.hyrrapp.modules.referral.fraud.risk.RiskRecommendation.HOLD_FOR_INVESTIGATION ||
                     riskAssessment.getRecommendation() == com.hyrrapp.modules.referral.fraud.risk.RiskRecommendation.FLAG_FOR_REVIEW)) {
                requiresApproval = true;
            }

            // High-value awards or candidate-hired milestones may require company admin approval
            boolean isHighValue = creditQty.compareTo(new BigDecimal("1000.00")) >= 0;
            boolean bypass = Boolean.TRUE.equals(request.getBypassApproval()) && isPlatformOrCompanyAdmin(submission.getCompanyId(), authentication);
            if (isHighValue && !bypass) {
                requiresApproval = true;
            }
        }

        // 8. Formulate Outcome
        CreditAwardEligibilityStatus outcomeStatus;
        CreditRewardLifecycleState recommendedState;
        String decisionCode;
        String rationale;

        if (!violations.isEmpty()) {
            if (violations.stream().anyMatch(v -> v.contains("ERR_SELF_REFERRAL_DISALLOWED") || v.contains("ERR_REFERRAL_DISQUALIFIED") || v.contains("ERR_FRAUD_RISK_DISQUALIFIED"))) {
                outcomeStatus = CreditAwardEligibilityStatus.REJECTED;
                recommendedState = CreditRewardLifecycleState.CANCELLED;
                decisionCode = "REJECTED_DISQUALIFIED";
                rationale = "Referral is permanently disqualified from reward eligibility.";
            } else if (violations.stream().anyMatch(v -> v.contains("ERR_QUALIFYING_MILESTONE_NOT_REACHED"))) {
                outcomeStatus = CreditAwardEligibilityStatus.PENDING_QUALIFICATION;
                recommendedState = CreditRewardLifecycleState.ELIGIBLE;
                decisionCode = "PENDING_QUALIFICATION";
                rationale = "Referral has not yet satisfied the required qualifying recruitment milestone.";
            } else {
                outcomeStatus = CreditAwardEligibilityStatus.INELIGIBLE;
                recommendedState = CreditRewardLifecycleState.ELIGIBLE;
                decisionCode = "INELIGIBLE";
                rationale = "Referral does not currently satisfy eligibility criteria: " + String.join("; ", violations);
            }
        } else if (requiresApproval) {
            outcomeStatus = CreditAwardEligibilityStatus.PENDING_APPROVAL;
            recommendedState = CreditRewardLifecycleState.APPROVED;
            decisionCode = "PENDING_APPROVAL";
            rationale = "Referral satisfies qualification conditions; pending administrative approval for credit issuance.";
        } else {
            outcomeStatus = CreditAwardEligibilityStatus.ELIGIBLE;
            recommendedState = (retentionDays > 0) ? CreditRewardLifecycleState.PENDING : CreditRewardLifecycleState.AVAILABLE;
            decisionCode = "ELIGIBLE_FOR_ISSUANCE";
            rationale = "Referral meets all eligibility requirements and is authorized for Hirr Credits issuance.";
        }

        return ReferralAwardEligibilityResultDto.builder()
                .referralSubmissionId(submission.getId())
                .companyId(submission.getCompanyId())
                .campaignId(submission.getCampaignId())
                .jobId(submission.getJobId())
                .referrerUserId(submission.getReferrerUserId())
                .candidateUserId(submission.getCandidateUserId())
                .qualifyingMilestone(request.getQualifyingMilestone())
                .sourceEligibilityType(eligibilityType)
                .eligibilityStatus(outcomeStatus)
                .eligible(outcomeStatus == CreditAwardEligibilityStatus.ELIGIBLE || outcomeStatus == CreditAwardEligibilityStatus.PENDING_APPROVAL)
                .requiresApproval(requiresApproval)
                .recommendedLifecycleState(recommendedState)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(creditQty)
                .retentionDays(retentionDays)
                .expirationDays(expirationDays)
                .policyId(policy != null ? policy.getId() : null)
                .policyReference(policy != null ? policy.getPolicyReference() : null)
                .policyVersion(policy != null ? policy.getPolicyVersion() : 1)
                .decisionCode(decisionCode)
                .rationale(rationale)
                .ruleViolations(violations)
                .evaluatedAt(evalTime)
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralCreditAwardDetailDto issueCreditAward(
            IssueCreditAwardWorkflowRequest request,
            Authentication authentication
    ) {
        if (request == null) {
            throw new ReferralDomainException("IssueCreditAwardWorkflowRequest cannot be null");
        }
        if (request.getReferralSubmissionId() == null) {
            throw new ReferralDomainException("referralSubmissionId is required");
        }
        if (request.getQualifyingMilestone() == null) {
            throw new ReferralDomainException("qualifyingMilestone is required");
        }
        if (request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for credit award issuance");
        }

        String idempotencyKey = request.getIdempotencyKey().trim();

        // 1. Idempotency Check by key
        Optional<ReferralCreditAwardRecordEntity> existingByIdem = creditAwardRepository.findByIdempotencyKey(idempotencyKey);
        if (existingByIdem.isPresent()) {
            ReferralCreditAwardRecordEntity award = existingByIdem.get();
            log.info("Idempotent replay for credit award ref={} with idempotencyKey={}", award.getCreditAwardReference(), idempotencyKey);
            return toAwardDetailDto(award, resolveWalletReference(award.getAccountPositionId()), true);
        }

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(request.getReferralSubmissionId())
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + request.getReferralSubmissionId()));

        verifyCompanyAdminOrPlatformAccess(submission.getCompanyId(), authentication);

        // Module 100: Pre-issuance Fraud Risk Protection: verify issuance is not blocked by active fraud case or high risk
        var fraudService = fraudRiskEvaluationServiceProvider != null ? fraudRiskEvaluationServiceProvider.getIfAvailable() : null;
        if (fraudService != null && fraudService.isIssuanceBlocked(submission.getId())) {
            throw new com.hyrrapp.modules.referral.fraud.exception.ReferralFraudRiskException(
                    "Credit award issuance blocked: Referral #" + submission.getId() + " is under active fraud investigation or flagged as high risk.");
        }

        var emergencyService = emergencyControlServiceProvider != null ? emergencyControlServiceProvider.getIfAvailable() : null;
        if (emergencyService != null) {
            emergencyService.assertOperationAllowed(
                    com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType.CREDIT_ISSUANCE,
                    submission.getCampaignId()
            );
        }

        String eligibilityType = (request.getSourceEligibilityType() != null && !request.getSourceEligibilityType().isBlank())
                ? request.getSourceEligibilityType().trim()
                : resolveDefaultEligibilityType(request.getQualifyingMilestone());

        // 2. Duplicate Check for (submissionId, milestone, eligibilityType)
        Optional<ReferralCreditAwardRecordEntity> existingByMilestone = creditAwardRepository
                .findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                        submission.getId(), request.getQualifyingMilestone(), eligibilityType
                );
        if (existingByMilestone.isPresent()) {
            ReferralCreditAwardRecordEntity award = existingByMilestone.get();
            log.info("Duplicate milestone award detected ref={} for submissionId={}, milestone={}; returning existing award",
                    award.getCreditAwardReference(), submission.getId(), request.getQualifyingMilestone());
            return toAwardDetailDto(award, resolveWalletReference(award.getAccountPositionId()), true);
        }

        // 3. Evaluate Eligibility
        EvaluateReferralAwardEligibilityRequest evalReq = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(submission.getId())
                .qualifyingMilestone(request.getQualifyingMilestone())
                .sourceEligibilityType(eligibilityType)
                .sourceEligibilityId(request.getSourceEligibilityId())
                .sourceEventId(request.getSourceEventId())
                .policyReference(request.getPolicyReference())
                .bypassApproval(request.getAutoApproveIfRequired())
                .evaluationTimestamp(LocalDateTime.now())
                .build();

        ReferralAwardEligibilityResultDto eval = evaluateEligibility(evalReq, authentication);

        if (!eval.isEligible()) {
            throw new ReferralDomainException("Referral is ineligible for credit reward issuance: " + eval.getRationale()
                    + " (" + String.join(", ", eval.getRuleViolations()) + ")");
        }

        BigDecimal creditQuantity = request.getOverrideCreditQuantity() != null
                ? request.getOverrideCreditQuantity().setScale(2, RoundingMode.HALF_UP)
                : eval.getCreditQuantity();

        if (creditQuantity.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ReferralDomainException("Credit award quantity must be strictly greater than zero");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        LocalDateTime now = LocalDateTime.now();

        // 4. Handle Pending Approval case if approval is required and auto-approve not set
        if (eval.isRequiresApproval() && !Boolean.TRUE.equals(request.getAutoApproveIfRequired())) {
            String awardRef = "RCA-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
            HirrCreditWalletSummaryDto wallet = walletService.provisionIndividualWallet(
                    submission.getReferrerUserId(), WalletProvisioningSource.REWARD_ISSUANCE, authentication
            );

            ReferralCreditAwardRecordEntity pendingAward = ReferralCreditAwardRecordEntity.builder()
                    .creditAwardReference(awardRef)
                    .companyId(submission.getCompanyId())
                    .campaignId(submission.getCampaignId())
                    .jobId(submission.getJobId())
                    .referralSubmissionId(submission.getId())
                    .referrerUserId(submission.getReferrerUserId())
                    .candidateUserId(submission.getCandidateUserId())
                    .accountPositionId(wallet.getWalletId())
                    .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                    .sourceType(request.getSourceType() != null ? request.getSourceType() : HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                    .sourceEligibilityType(eligibilityType)
                    .sourceEligibilityId(request.getSourceEligibilityId())
                    .qualifyingMilestone(request.getQualifyingMilestone())
                    .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                    .creditQuantity(creditQuantity)
                    .lifecycleState(CreditRewardLifecycleState.APPROVED)
                    .eligibilityStatus(CreditAwardEligibilityStatus.PENDING_APPROVAL)
                    .approvalStatus(CreditRewardApprovalStatus.PENDING_APPROVAL)
                    .issuanceStatus(CreditAwardIssuanceStatus.PENDING_APPROVAL)
                    .eligibilityEvaluatedAt(now)
                    .retentionDays(eval.getRetentionDays())
                    .policyId(eval.getPolicyId())
                    .policyReference(eval.getPolicyReference())
                    .policyVersion(eval.getPolicyVersion())
                    .sourceEventId(request.getSourceEventId())
                    .idempotencyKey(idempotencyKey)
                    .createdByUserId(actorUserId)
                    .updatedByUserId(actorUserId)
                    .build();

            ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(pendingAward);
            recordDomainAudit(saved.getId(), saved.getCompanyId(), actorUserId, actorRole,
                    "CREATE_PENDING_APPROVAL_AWARD", null, "PENDING_APPROVAL",
                    "Award pending manual approval: " + request.getApprovalNotes(), awardRef);

            return toAwardDetailDto(saved, wallet.getWalletReference(), false);
        }

        // 5. Execute Immediate Atomic Issuance with Ledger Mutation
        return executeAtomicIssuance(
                submission,
                request.getQualifyingMilestone(),
                eligibilityType,
                request.getSourceEligibilityId(),
                request.getSourceType(),
                creditQuantity,
                eval,
                request.getSourceEventId(),
                idempotencyKey,
                CreditRewardApprovalStatus.AUTO_APPROVED,
                actorUserId,
                actorRole,
                request.getIssuanceNotes(),
                authentication
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralCreditAwardDetailDto approveCreditAward(
            String creditAwardReference,
            ApproveCreditAwardRequest request,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required");
        }
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new ReferralDomainException("idempotencyKey is required for approval");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository.findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found with reference: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        if (award.getIssuanceStatus() == CreditAwardIssuanceStatus.ISSUED) {
            log.info("Credit award ref={} is already ISSUED; returning current award", award.getCreditAwardReference());
            return toAwardDetailDto(award, resolveWalletReference(award.getAccountPositionId()), true);
        }

        if (award.getApprovalStatus() != CreditRewardApprovalStatus.PENDING_APPROVAL) {
            throw new ReferralDomainException("Credit award " + creditAwardReference + " is not pending approval (current: "
                    + award.getApprovalStatus() + ")");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);
        LocalDateTime now = LocalDateTime.now();

        // Resolve wallet
        HirrCreditAccountPositionEntity wallet = accountPositionRepository.findById(award.getAccountPositionId())
                .orElseThrow(() -> new ReferralNotFoundException("Wallet position not found for award: " + creditAwardReference));

        CreditRewardLifecycleState targetState = (award.getRetentionDays() > 0)
                ? CreditRewardLifecycleState.PENDING
                : CreditRewardLifecycleState.AVAILABLE;

        // Post immutable ledger transaction
        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(wallet.getId())
                .walletReference(wallet.getAccountReference())
                .accountType(award.getAccountType())
                .ownerUserId(award.getReferrerUserId())
                .companyId(award.getCompanyId())
                .creditAwardId(award.getId())
                .creditAwardReference(award.getCreditAwardReference())
                .referralSubmissionId(award.getReferralSubmissionId())
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(award.getSourceType())
                .creditQuantity(award.getCreditQuantity())
                .targetLifecycleState(targetState)
                .policyReference(award.getPolicyReference())
                .policyVersion(award.getPolicyVersion())
                .reason("Referral award approved and issued ref=" + award.getCreditAwardReference()
                        + (request.getApprovalNotes() != null ? ": " + request.getApprovalNotes() : ""))
                .idempotencyKey("TX:APPROVE:" + request.getIdempotencyKey().trim())
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx = ledgerService.recordTransaction(ledgerReq, authentication);

        award.setLedgerTransactionReference(ledgerTx.getTransactionReference());
        award.setApprovalStatus(CreditRewardApprovalStatus.APPROVED);
        award.setApprovedByUserId(actorUserId);
        award.setApprovedAt(now);
        award.setIssuanceStatus(CreditAwardIssuanceStatus.ISSUED);
        award.setLifecycleState(targetState);
        award.setIssuedAt(now);

        if (targetState == CreditRewardLifecycleState.AVAILABLE) {
            award.setAvailableCreditQuantity(award.getCreditQuantity());
            award.setMaturedAt(now);
        }

        ReferralCreditAwardRecordEntity updatedAward = creditAwardRepository.save(award);
        recordDomainAudit(updatedAward.getId(), updatedAward.getCompanyId(), actorUserId, actorRole,
                "APPROVE_AND_ISSUE_AWARD", "PENDING_APPROVAL", "ISSUED",
                "Award approved and issued txRef=" + ledgerTx.getTransactionReference(), award.getCreditAwardReference());

        return toAwardDetailDto(updatedAward, wallet.getAccountReference(), false);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralCreditAwardDetailDto rejectCreditAward(
            String creditAwardReference,
            RejectCreditAwardRequest request,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required");
        }
        if (request == null || request.getRejectionReason() == null || request.getRejectionReason().isBlank()) {
            throw new ReferralDomainException("rejectionReason is required for rejecting an award");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository.findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found with reference: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        if (award.getIssuanceStatus() == CreditAwardIssuanceStatus.ISSUED) {
            throw new ReferralDomainException("Cannot reject an award that has already been issued to the ledger (ref="
                    + creditAwardReference + "). Reversals must use the compensating reversal workflow.");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        award.setApprovalStatus(CreditRewardApprovalStatus.REJECTED);
        award.setIssuanceStatus(CreditAwardIssuanceStatus.REJECTED);
        award.setLifecycleState(CreditRewardLifecycleState.CANCELLED);
        award.setRejectionReason(request.getRejectionReason().trim());

        ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);
        recordDomainAudit(saved.getId(), saved.getCompanyId(), actorUserId, actorRole,
                "REJECT_CREDIT_AWARD", "PENDING_APPROVAL", "REJECTED",
                "Award rejected: " + request.getRejectionReason(), creditAwardReference);

        return toAwardDetailDto(saved, resolveWalletReference(saved.getAccountPositionId()), false);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralCreditAwardDetailDto reEvaluateCreditAward(
            String creditAwardReference,
            ReEvaluateCreditAwardRequest request,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository.findWithLockByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found with reference: " + creditAwardReference));

        verifyCompanyAdminOrPlatformAccess(award.getCompanyId(), authentication);

        if (award.getIssuanceStatus() == CreditAwardIssuanceStatus.ISSUED) {
            throw new ReferralDomainException("Cannot re-evaluate an already issued credit award (ref=" + creditAwardReference + ")");
        }

        EvaluateReferralAwardEligibilityRequest evalReq = EvaluateReferralAwardEligibilityRequest.builder()
                .referralSubmissionId(award.getReferralSubmissionId())
                .qualifyingMilestone(award.getQualifyingMilestone())
                .sourceEligibilityType(award.getSourceEligibilityType())
                .policyReference(award.getPolicyReference())
                .evaluationTimestamp(LocalDateTime.now())
                .build();

        ReferralAwardEligibilityResultDto eval = evaluateEligibility(evalReq, authentication);

        award.setEligibilityStatus(eval.getEligibilityStatus());
        award.setEligibilityEvaluatedAt(LocalDateTime.now());

        if (eval.isEligible()) {
            award.setRejectionReason(null);
            if (eval.isRequiresApproval()) {
                award.setApprovalStatus(CreditRewardApprovalStatus.PENDING_APPROVAL);
                award.setIssuanceStatus(CreditAwardIssuanceStatus.PENDING_APPROVAL);
            } else {
                award.setApprovalStatus(CreditRewardApprovalStatus.AUTO_APPROVED);
            }
        }

        ReferralCreditAwardRecordEntity saved = creditAwardRepository.save(award);
        return toAwardDetailDto(saved, resolveWalletReference(saved.getAccountPositionId()), false);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralCreditAwardDetailDto getCreditAward(
            String creditAwardReference,
            Authentication authentication
    ) {
        if (creditAwardReference == null || creditAwardReference.isBlank()) {
            throw new ReferralDomainException("creditAwardReference is required");
        }

        ReferralCreditAwardRecordEntity award = creditAwardRepository.findByCreditAwardReference(creditAwardReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Credit award not found with reference: " + creditAwardReference));

        verifyCompanyOrUserAccess(award.getCompanyId(), award.getReferrerUserId(), authentication);

        return toAwardDetailDto(award, resolveWalletReference(award.getAccountPositionId()), false);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralCreditAwardDetailDto> listCreditAwards(
            CreditAwardFilterRequest filter,
            Pageable pageable,
            Authentication authentication
    ) {
        Specification<ReferralCreditAwardRecordEntity> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (filter != null) {
                if (filter.getCompanyId() != null) {
                    verifyCompanyOrAdminAccess(filter.getCompanyId(), authentication);
                    predicates.add(cb.equal(root.get("companyId"), filter.getCompanyId()));
                }
                if (filter.getCampaignId() != null) {
                    predicates.add(cb.equal(root.get("campaignId"), filter.getCampaignId()));
                }
                if (filter.getReferrerUserId() != null) {
                    predicates.add(cb.equal(root.get("referrerUserId"), filter.getReferrerUserId()));
                }
                if (filter.getReferralSubmissionId() != null) {
                    predicates.add(cb.equal(root.get("referralSubmissionId"), filter.getReferralSubmissionId()));
                }
                if (filter.getQualifyingMilestone() != null) {
                    predicates.add(cb.equal(root.get("qualifyingMilestone"), filter.getQualifyingMilestone()));
                }
                if (filter.getIssuanceStatus() != null) {
                    predicates.add(cb.equal(root.get("issuanceStatus"), filter.getIssuanceStatus()));
                }
                if (filter.getApprovalStatus() != null) {
                    predicates.add(cb.equal(root.get("approvalStatus"), filter.getApprovalStatus()));
                }
                if (filter.getLifecycleState() != null) {
                    predicates.add(cb.equal(root.get("lifecycleState"), filter.getLifecycleState()));
                }
                if (filter.getFromDate() != null) {
                    predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), filter.getFromDate()));
                }
                if (filter.getToDate() != null) {
                    predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), filter.getToDate()));
                }
            }

            // Enforce caller security scope if not platform admin
            if (!isPlatformAdmin(authentication)) {
                UserPrincipal principal = extractPrincipalOrThrow(authentication);
                if (principal.getRole() == Role.USER) {
                    predicates.add(cb.equal(root.get("referrerUserId"), principal.getId()));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ReferralCreditAwardRecordEntity> page = creditAwardRepository.findAll(spec, pageable);
        return page.map(award -> toAwardDetailDto(award, resolveWalletReference(award.getAccountPositionId()), false));
    }

    // =========================================================================
    // Internal Helper Methods
    // =========================================================================

    private ReferralCreditAwardDetailDto executeAtomicIssuance(
            ReferralSubmissionEntity submission,
            RewardMilestone milestone,
            String eligibilityType,
            Long sourceEligibilityId,
            HirrCreditSourceType sourceType,
            BigDecimal creditQuantity,
            ReferralAwardEligibilityResultDto eval,
            String sourceEventId,
            String idempotencyKey,
            CreditRewardApprovalStatus approvalStatus,
            Long actorUserId,
            String actorRole,
            String issuanceNotes,
            Authentication authentication
    ) {
        LocalDateTime now = LocalDateTime.now();
        HirrCreditWalletSummaryDto wallet = walletService.provisionIndividualWallet(
                submission.getReferrerUserId(), WalletProvisioningSource.REWARD_ISSUANCE, authentication
        );

        int retentionDays = eval.getRetentionDays() != null ? eval.getRetentionDays() : 0;
        int expirationDays = eval.getExpirationDays() != null ? eval.getExpirationDays() : 365;
        CreditRewardLifecycleState targetState = (retentionDays > 0)
                ? CreditRewardLifecycleState.PENDING
                : CreditRewardLifecycleState.AVAILABLE;

        LocalDateTime retentionStart = now;
        LocalDateTime retentionEnd = retentionDays > 0 ? retentionStart.plusDays(retentionDays) : retentionStart;
        LocalDateTime maturedAt = (targetState == CreditRewardLifecycleState.AVAILABLE) ? now : null;
        LocalDateTime expirationAt = (targetState == CreditRewardLifecycleState.AVAILABLE) ? now.plusDays(expirationDays) : null;

        String awardRef = "RCA-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();

        ReferralCreditAwardRecordEntity award = ReferralCreditAwardRecordEntity.builder()
                .creditAwardReference(awardRef)
                .companyId(submission.getCompanyId())
                .campaignId(submission.getCampaignId())
                .jobId(submission.getJobId())
                .referralSubmissionId(submission.getId())
                .referrerUserId(submission.getReferrerUserId())
                .candidateUserId(submission.getCandidateUserId())
                .accountPositionId(wallet.getWalletId())
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .sourceType(sourceType != null ? sourceType : HirrCreditSourceType.REFERRAL_HIRING_REWARD)
                .sourceEligibilityType(eligibilityType)
                .sourceEligibilityId(sourceEligibilityId)
                .qualifyingMilestone(milestone)
                .rewardUnitType(RewardUnitType.HIRR_CREDITS)
                .creditQuantity(creditQuantity)
                .availableCreditQuantity(targetState == CreditRewardLifecycleState.AVAILABLE ? creditQuantity : BigDecimal.ZERO.setScale(2))
                .redeemedCreditQuantity(BigDecimal.ZERO.setScale(2))
                .reversedCreditQuantity(BigDecimal.ZERO.setScale(2))
                .expiredCreditQuantity(BigDecimal.ZERO.setScale(2))
                .unrecoveredCreditQuantity(BigDecimal.ZERO.setScale(2))
                .lifecycleState(targetState)
                .eligibilityStatus(CreditAwardEligibilityStatus.ELIGIBLE)
                .approvalStatus(approvalStatus)
                .issuanceStatus(CreditAwardIssuanceStatus.ISSUED)
                .eligibilityEvaluatedAt(now)
                .issuedAt(now)
                .retentionDays(retentionDays)
                .retentionStartsAt(retentionStart)
                .retentionEndsAt(retentionEnd)
                .maturedAt(maturedAt)
                .expirationAt(expirationAt)
                .policyId(eval.getPolicyId())
                .policyReference(eval.getPolicyReference())
                .policyVersion(eval.getPolicyVersion())
                .sourceEventId(sourceEventId)
                .idempotencyKey(idempotencyKey)
                .createdByUserId(actorUserId)
                .updatedByUserId(actorUserId)
                .build();

        ReferralCreditAwardRecordEntity savedAward;
        try {
            savedAward = creditAwardRepository.save(award);
        } catch (DataIntegrityViolationException ex) {
            log.info("Concurrent credit award creation detected for submissionId={} milestone={}; querying existing",
                    submission.getId(), milestone);
            return creditAwardRepository
                    .findByReferralSubmissionIdAndQualifyingMilestoneAndSourceEligibilityType(
                            submission.getId(), milestone, eligibilityType)
                    .map(existing -> toAwardDetailDto(existing, wallet.getWalletReference(), true))
                    .orElseThrow(() -> ex);
        }

        // Record immutable ledger entry via Module 61 ledger service
        RecordLedgerTransactionRequest ledgerReq = RecordLedgerTransactionRequest.builder()
                .accountPositionId(wallet.getWalletId())
                .walletReference(wallet.getWalletReference())
                .accountType(HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT)
                .ownerUserId(submission.getReferrerUserId())
                .companyId(submission.getCompanyId())
                .creditAwardId(savedAward.getId())
                .creditAwardReference(savedAward.getCreditAwardReference())
                .referralSubmissionId(submission.getId())
                .transactionType(HirrCreditTransactionType.REFERRAL_CREDIT_AWARD)
                .sourceType(savedAward.getSourceType())
                .creditQuantity(creditQuantity)
                .targetLifecycleState(targetState)
                .policyReference(savedAward.getPolicyReference())
                .policyVersion(savedAward.getPolicyVersion())
                .reason("Referral award issued for submission #" + submission.getId() + " milestone=" + milestone
                        + (issuanceNotes != null ? " (" + issuanceNotes + ")" : ""))
                .idempotencyKey("TX:AWARD:" + idempotencyKey)
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .build();

        HirrCreditLedgerTransactionDto ledgerTx = ledgerService.recordTransaction(ledgerReq, authentication);

        // Link ledger reference back to award
        savedAward.setLedgerTransactionReference(ledgerTx.getTransactionReference());
        ReferralCreditAwardRecordEntity finalAward = creditAwardRepository.save(savedAward);

        recordDomainAudit(finalAward.getId(), finalAward.getCompanyId(), actorUserId, actorRole,
                "ISSUE_REFERRAL_CREDIT_AWARD", null, "ISSUED",
                "Issued credit award ref=" + awardRef + " txRef=" + ledgerTx.getTransactionReference() + " qty=" + creditQuantity,
                awardRef);

        log.info("Successfully issued credit award ref={} with ledgerTxRef={} for submissionId={}",
                awardRef, ledgerTx.getTransactionReference(), submission.getId());

        return toAwardDetailDto(finalAward, wallet.getWalletReference(), false);
    }

    private boolean isMilestoneSatisfied(ReferralLifecycleState currentState, RewardMilestone milestone) {
        if (currentState == null || milestone == null) {
            return false;
        }

        if (currentState == ReferralLifecycleState.DISQUALIFIED
                || currentState == ReferralLifecycleState.CANCELLED
                || currentState == ReferralLifecycleState.EXPIRED) {
            return false;
        }

        return switch (milestone) {
            case QUALIFIED_REFERRAL -> currentState != ReferralLifecycleState.DRAFT;
            case APPLICATION_SUBMITTED -> currentState != ReferralLifecycleState.DRAFT
                    && currentState != ReferralLifecycleState.SUBMITTED;
            case INTERVIEW_SCHEDULED, FIRST_INTERVIEW_COMPLETED, INTERVIEW_COMPLETED ->
                    currentState == ReferralLifecycleState.IN_RECRUITMENT
                    || currentState == ReferralLifecycleState.COMPLETED;
            case OFFER_ACCEPTED, CANDIDATE_HIRED, RETENTION_PROBATION_COMPLETED ->
                    currentState == ReferralLifecycleState.IN_RECRUITMENT
                    || currentState == ReferralLifecycleState.COMPLETED;
        };
    }

    private HirrCreditRewardPolicyEntity resolveApplicablePolicy(Long companyId, Long campaignId, Long jobId, String policyRef) {
        if (policyRef != null && !policyRef.isBlank()) {
            return rewardPolicyRepository.findByPolicyReference(policyRef.trim()).orElse(null);
        }
        if (companyId == null) {
            return null;
        }
        if (campaignId != null) {
            List<HirrCreditRewardPolicyEntity> campaignPolicies = rewardPolicyRepository
                    .findByCompanyIdAndCampaignIdAndStatusOrderByPolicyVersionDesc(companyId, campaignId, CreditPolicyStatus.ACTIVE);
            if (!campaignPolicies.isEmpty()) {
                return campaignPolicies.get(0);
            }
        }
        List<HirrCreditRewardPolicyEntity> companyPolicies = rewardPolicyRepository
                .findByCompanyIdAndStatusOrderByPolicyVersionDesc(companyId, CreditPolicyStatus.ACTIVE);
        return !companyPolicies.isEmpty() ? companyPolicies.get(0) : null;
    }

    private BigDecimal resolveCreditQuantity(HirrCreditRewardPolicyEntity policy, ReferralCampaignEntity campaign, RewardMilestone milestone) {
        if (policy != null) {
            if (milestone == RewardMilestone.CANDIDATE_HIRED && policy.getHiringCreditQuantity() != null
                    && policy.getHiringCreditQuantity().compareTo(BigDecimal.ZERO) > 0) {
                return policy.getHiringCreditQuantity();
            }
            if ((milestone == RewardMilestone.INTERVIEW_COMPLETED
                    || milestone == RewardMilestone.FIRST_INTERVIEW_COMPLETED
                    || milestone == RewardMilestone.INTERVIEW_SCHEDULED)
                    && policy.getInterviewMicroCreditQuantity() != null
                    && policy.getInterviewMicroCreditQuantity().compareTo(BigDecimal.ZERO) > 0) {
                return policy.getInterviewMicroCreditQuantity();
            }
            if (policy.getBaseCreditQuantity() != null && policy.getBaseCreditQuantity().compareTo(BigDecimal.ZERO) > 0) {
                return policy.getBaseCreditQuantity();
            }
        }

        if (campaign != null) {
            if (campaign.getDefaultCreditReward() != null && campaign.getDefaultCreditReward().compareTo(BigDecimal.ZERO) > 0) {
                return campaign.getDefaultCreditReward().setScale(2, RoundingMode.HALF_UP);
            }
            if (campaign.getBountyAmount() != null && campaign.getBountyAmount().compareTo(BigDecimal.ZERO) > 0) {
                return campaign.getBountyAmount().setScale(2, RoundingMode.HALF_UP);
            }
        }

        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveDefaultEligibilityType(RewardMilestone milestone) {
        return switch (milestone) {
            case CANDIDATE_HIRED -> "HIRING_REWARD";
            case INTERVIEW_COMPLETED, FIRST_INTERVIEW_COMPLETED, INTERVIEW_SCHEDULED -> "INTERVIEW_MICRO_REWARD";
            case RETENTION_PROBATION_COMPLETED -> "RETENTION_BONUS";
            default -> "REFERRAL_MILESTONE_REWARD";
        };
    }

    private String resolveWalletReference(Long accountPositionId) {
        if (accountPositionId == null) {
            return null;
        }
        return accountPositionRepository.findById(accountPositionId)
                .map(HirrCreditAccountPositionEntity::getAccountReference)
                .orElse(null);
    }

    private void verifyCompanyOrUserAccess(Long companyId, Long referrerUserId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        if (referrerUserId != null && referrerUserId.equals(principal.getId())) {
            return;
        }
        if (companyId != null) {
            CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                    .orElseThrow(() -> new ReferralAccessDeniedException("Access denied: user does not belong to companyId " + companyId));
            if (member.getStatus() == CompanyMemberStatus.ACTIVE) {
                return;
            }
        }
        throw new ReferralAccessDeniedException("Access denied: cannot inspect referral award records for another user/company");
    }

    private void verifyCompanyAdminOrPlatformAccess(Long companyId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new ReferralAccessDeniedException("Access denied: user does not belong to companyId " + companyId));
        if (member.getStatus() != CompanyMemberStatus.ACTIVE || !PERMITTED_APPROVAL_ROLES.contains(member.getRole())) {
            throw new ReferralAccessDeniedException("Access denied: only COMPANY_OWNER or COMPANY_ADMIN may issue or approve awards");
        }
    }

    private void verifyCompanyOrAdminAccess(Long companyId, Authentication authentication) {
        if (authentication == null) {
            return;
        }
        UserPrincipal principal = extractPrincipalOrThrow(authentication);
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return;
        }
        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .orElseThrow(() -> new ReferralAccessDeniedException("Access denied: user does not belong to companyId " + companyId));
        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new ReferralAccessDeniedException("Access denied: user is not an active member of companyId " + companyId);
        }
    }

    private boolean isPlatformOrCompanyAdmin(Long companyId, Authentication authentication) {
        if (authentication == null) {
            return false;
        }
        if (!(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            return false;
        }
        if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN) {
            return true;
        }
        return companyMemberRepository.findByCompanyIdAndUserId(companyId, principal.getId())
                .map(m -> m.getStatus() == CompanyMemberStatus.ACTIVE && PERMITTED_APPROVAL_ROLES.contains(m.getRole()))
                .orElse(false);
    }

    private boolean isPlatformAdmin(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.ADMIN;
        }
        return false;
    }

    private UserPrincipal extractPrincipalOrThrow(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new UnauthorizedException("Authenticated UserPrincipal is required");
        }
        return principal;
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
        return "SYSTEM";
    }

    private void recordDomainAudit(
            Long entityId,
            Long companyId,
            Long actorUserId,
            String actorRole,
            String action,
            String previousState,
            String newState,
            String reason,
            String correlationId
    ) {
        try {
            HirrCreditDomainAuditLogEntity logEntity = HirrCreditDomainAuditLogEntity.builder()
                    .auditReference("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .entityType("REFERRAL_CREDIT_AWARD")
                    .entityId(entityId)
                    .companyId(companyId)
                    .actorUserId(actorUserId)
                    .actorRole(actorRole != null ? actorRole : "SYSTEM")
                    .action(action)
                    .previousState(previousState)
                    .newState(newState)
                    .reason(reason)
                    .correlationId(correlationId)
                    .build();
            auditLogRepository.save(logEntity);
        } catch (Exception e) {
            log.error("Failed to write domain audit log for award entityId={}: {}", entityId, e.getMessage());
        }
    }

    private ReferralCreditAwardDetailDto toAwardDetailDto(
            ReferralCreditAwardRecordEntity entity,
            String walletRef,
            boolean isIdempotentReplay
    ) {
        return ReferralCreditAwardDetailDto.builder()
                .id(entity.getId())
                .creditAwardReference(entity.getCreditAwardReference())
                .companyId(entity.getCompanyId())
                .campaignId(entity.getCampaignId())
                .jobId(entity.getJobId())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .referrerUserId(entity.getReferrerUserId())
                .candidateUserId(entity.getCandidateUserId())
                .accountPositionId(entity.getAccountPositionId())
                .recipientWalletReference(walletRef)
                .accountType(entity.getAccountType())
                .sourceType(entity.getSourceType())
                .sourceEligibilityType(entity.getSourceEligibilityType())
                .sourceEligibilityId(entity.getSourceEligibilityId())
                .qualifyingMilestone(entity.getQualifyingMilestone())
                .rewardUnitType(entity.getRewardUnitType())
                .creditQuantity(entity.getCreditQuantity())
                .availableCreditQuantity(entity.getAvailableCreditQuantity())
                .redeemedCreditQuantity(entity.getRedeemedCreditQuantity())
                .reversedCreditQuantity(entity.getReversedCreditQuantity())
                .expiredCreditQuantity(entity.getExpiredCreditQuantity())
                .unrecoveredCreditQuantity(entity.getUnrecoveredCreditQuantity())
                .lifecycleState(entity.getLifecycleState())
                .eligibilityStatus(entity.getEligibilityStatus())
                .approvalStatus(entity.getApprovalStatus())
                .issuanceStatus(entity.getIssuanceStatus())
                .approvedByUserId(entity.getApprovedByUserId())
                .approvedAt(entity.getApprovedAt())
                .rejectionReason(entity.getRejectionReason())
                .ledgerTransactionReference(entity.getLedgerTransactionReference())
                .retentionDays(entity.getRetentionDays())
                .retentionStartsAt(entity.getRetentionStartsAt())
                .retentionEndsAt(entity.getRetentionEndsAt())
                .maturedAt(entity.getMaturedAt())
                .expirationAt(entity.getExpirationAt())
                .cancelledOrReversedAt(entity.getCancelledOrReversedAt())
                .fraudInvestigationOpen(Boolean.TRUE.equals(entity.getFraudInvestigationOpen()))
                .fraudConfirmed(Boolean.TRUE.equals(entity.getFraudConfirmed()))
                .policyId(entity.getPolicyId())
                .policyReference(entity.getPolicyReference())
                .policyVersion(entity.getPolicyVersion())
                .sourceEventId(entity.getSourceEventId())
                .idempotencyKey(entity.getIdempotencyKey())
                .idempotentReplay(isIdempotentReplay)
                .eligibilityEvaluatedAt(entity.getEligibilityEvaluatedAt())
                .issuedAt(entity.getIssuedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

