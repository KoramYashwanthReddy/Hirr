package com.hyrrapp.modules.referral.dispute.service.impl;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.credits.dto.CreditReconciliationFindingDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditLedgerTransactionDto;
import com.hyrrapp.modules.referral.credits.dto.HirrCreditWalletSummaryDto;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditAccountPositionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditLedgerTransactionEntity;
import com.hyrrapp.modules.referral.credits.entity.HirrCreditReconciliationFindingEntity;
import com.hyrrapp.modules.referral.credits.entity.ReferralCreditAwardRecordEntity;
import com.hyrrapp.modules.referral.credits.enums.HirrCreditAccountType;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditAccountPositionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditLedgerTransactionRepository;
import com.hyrrapp.modules.referral.credits.repository.HirrCreditReconciliationFindingRepository;
import com.hyrrapp.modules.referral.credits.repository.ReferralCreditAwardRecordRepository;
import com.hyrrapp.modules.referral.dispute.dto.*;
import com.hyrrapp.modules.referral.dispute.entity.ReferralCreditAdjustmentEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeAuditEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeEntity;
import com.hyrrapp.modules.referral.dispute.entity.ReferralDisputeMessageEntity;
import com.hyrrapp.modules.referral.dispute.enums.*;
import com.hyrrapp.modules.referral.dispute.repository.ReferralCreditAdjustmentRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeAuditRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeMessageRepository;
import com.hyrrapp.modules.referral.dispute.repository.ReferralDisputeRepository;
import com.hyrrapp.modules.referral.dispute.service.ReferralDisputeService;
import com.hyrrapp.modules.referral.entity.ReferralCampaignEntity;
import com.hyrrapp.modules.referral.entity.ReferralSubmissionEntity;
import com.hyrrapp.modules.referral.exception.ReferralAccessDeniedException;
import com.hyrrapp.modules.referral.exception.ReferralConflictException;
import com.hyrrapp.modules.referral.exception.ReferralDomainException;
import com.hyrrapp.modules.referral.exception.ReferralNotFoundException;
import com.hyrrapp.modules.referral.repository.ReferralCampaignRepository;
import com.hyrrapp.modules.referral.repository.ReferralSubmissionRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ReferralDisputeServiceImpl implements ReferralDisputeService {

    private final ReferralDisputeRepository disputeRepository;
    private final ReferralCreditAdjustmentRepository creditAdjustmentRepository;
    private final ReferralDisputeMessageRepository disputeMessageRepository;
    private final ReferralDisputeAuditRepository disputeAuditRepository;
    private final ReferralSubmissionRepository referralSubmissionRepository;
    private final ReferralCreditAwardRecordRepository creditAwardRecordRepository;
    private final HirrCreditAccountPositionRepository accountPositionRepository;
    private final HirrCreditLedgerTransactionRepository ledgerTransactionRepository;
    private final HirrCreditReconciliationFindingRepository reconciliationFindingRepository;
    private final ReferralCampaignRepository referralCampaignRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto submitDispute(
            CreateReferralDisputeRequest request,
            Authentication authentication
    ) {
        Long actorUserId = extractActorUserId(authentication);
        String actorEmail = extractActorEmail(authentication);
        String actorRole = extractActorRole(authentication);

        if (request == null) {
            throw new ReferralDomainException("Dispute request cannot be null");
        }
        if (request.getReferralSubmissionId() == null) {
            throw new ReferralDomainException("Referral submission ID is required");
        }

        // 1. Validate submission exists
        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(request.getReferralSubmissionId())
                .orElseThrow(() -> new ReferralNotFoundException("Referral submission not found with id: " + request.getReferralSubmissionId()));

        // 2. Validate submitter eligibility
        boolean isReferrer = submission.getReferrerUserId() != null && submission.getReferrerUserId().equals(actorUserId);
        boolean isCandidate = submission.getCandidateUserId() != null && submission.getCandidateUserId().equals(actorUserId);
        boolean isPlatformAdmin = isPlatformAdmin(authentication);
        boolean isCompanyAdmin = isCompanyMemberOrAdmin(submission.getCompanyId(), authentication);

        if (!isReferrer && !isCandidate && !isPlatformAdmin && !isCompanyAdmin) {
            throw new ReferralAccessDeniedException("Access denied: You are not authorized to submit a dispute for referral submission #" + submission.getId());
        }

        // 3. Duplicate prevention: check active dispute on this referral
        List<ReferralDisputeEntity> activeDisputes = disputeRepository.findActiveDisputesBySubmissionId(submission.getId());
        if (!activeDisputes.isEmpty()) {
            throw new ReferralConflictException("An active dispute already exists for referral submission #" + submission.getId() + " (" + activeDisputes.get(0).getDisputeReference() + ")");
        }

        // 4. Resolve reward and wallet references
        ReferralCreditAwardRecordEntity awardRecord = null;
        if (request.getCreditAwardId() != null) {
            awardRecord = creditAwardRecordRepository.findById(request.getCreditAwardId())
                    .orElse(null);
        } else if (request.getCreditAwardReference() != null && !request.getCreditAwardReference().isBlank()) {
            awardRecord = creditAwardRecordRepository.findByCreditAwardReference(request.getCreditAwardReference().trim())
                    .orElse(null);
        } else {
            List<ReferralCreditAwardRecordEntity> awards = creditAwardRecordRepository.findByReferralSubmissionIdOrderByCreatedAtDesc(submission.getId());
            if (!awards.isEmpty()) {
                awardRecord = awards.get(0);
            }
        }

        HirrCreditAccountPositionEntity wallet = null;
        if (submission.getReferrerUserId() != null) {
            wallet = accountPositionRepository.findByAccountTypeAndOwnerUserId(
                    HirrCreditAccountType.INDIVIDUAL_CREDIT_ACCOUNT, submission.getReferrerUserId()
            ).orElse(null);
        }

        // 5. Generate unique dispute reference
        String disputeRef = "DSP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        // 6. Build and save entity
        ReferralDisputeEntity dispute = ReferralDisputeEntity.builder()
                .disputeReference(disputeRef)
                .referralSubmissionId(submission.getId())
                .creditAwardId(awardRecord != null ? awardRecord.getId() : null)
                .creditAwardReference(awardRecord != null ? awardRecord.getCreditAwardReference() : null)
                .walletReference(wallet != null ? wallet.getAccountReference() : null)
                .accountPositionId(wallet != null ? wallet.getId() : null)
                .companyId(submission.getCompanyId())
                .submitterUserId(actorUserId)
                .submitterEmail(actorEmail)
                .submitterRole(actorRole)
                .disputeCategory(request.getDisputeCategory())
                .status(DisputeStatus.SUBMITTED)
                .disputeReason(request.getDisputeReason())
                .expectedCredits(request.getExpectedCredits())
                .actualCredits(request.getActualCredits())
                .reopenedCount(0)
                .adjustmentRequired(false)
                .build();

        ReferralDisputeEntity savedDispute = disputeRepository.save(dispute);

        // 7. Initial message
        ReferralDisputeMessageEntity initialMsg = ReferralDisputeMessageEntity.builder()
                .disputeId(savedDispute.getId())
                .senderUserId(actorUserId)
                .senderEmail(actorEmail)
                .senderRole(actorRole)
                .messageType(DisputeMessageType.NOTE)
                .messageText("Dispute submitted under category: " + request.getDisputeCategory().getDisplayName() + ". Reason: " + request.getDisputeReason())
                .build();
        disputeMessageRepository.save(initialMsg);

        // 8. Initial audit record
        recordAudit(savedDispute.getId(), disputeRef, DisputeAuditAction.DISPUTE_SUBMITTED,
                null, DisputeStatus.SUBMITTED.name(), actorUserId, actorRole,
                "Dispute submitted by user #" + actorUserId, submission.getId().toString());

        log.info("Created referral dispute ref={} for submission #{} by user #{}",
                disputeRef, submission.getId(), actorUserId);

        return toDetailDto(savedDispute);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralDisputeSummaryDto> getMyDisputes(Pageable pageable, Authentication authentication) {
        Long actorUserId = extractActorUserId(authentication);
        Page<ReferralDisputeEntity> page = disputeRepository.findBySubmitterUserId(actorUserId, pageable);
        return page.map(this::toSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralDisputeSummaryDto> searchSuperAdminQueue(
            DisputeStatus status,
            DisputeCategory category,
            Long companyId,
            Long assignedToUserId,
            String query,
            LocalDateTime startDate,
            LocalDateTime endDate,
            Pageable pageable,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Super Admin dispute queue access denied");

        Specification<ReferralDisputeEntity> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (category != null) {
                predicates.add(cb.equal(root.get("disputeCategory"), category));
            }
            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }
            if (assignedToUserId != null) {
                predicates.add(cb.equal(root.get("assignedToUserId"), assignedToUserId));
            }
            if (startDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), startDate));
            }
            if (endDate != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), endDate));
            }
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase() + "%";
                Predicate refPred = cb.like(cb.lower(root.get("disputeReference")), pattern);
                Predicate reasonPred = cb.like(cb.lower(root.get("disputeReason")), pattern);
                Predicate emailPred = cb.like(cb.lower(root.get("submitterEmail")), pattern);
                predicates.add(cb.or(refPred, reasonPred, emailPred));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ReferralDisputeEntity> page = disputeRepository.findAll(spec, pageable);
        return page.map(this::toSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReferralDisputeSummaryDto> getCompanyDisputes(
            Long companyId,
            DisputeStatus status,
            Pageable pageable,
            Authentication authentication
    ) {
        verifyCompanyAccess(companyId, authentication);

        Specification<ReferralDisputeEntity> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("companyId"), companyId));
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };

        Page<ReferralDisputeEntity> page = disputeRepository.findAll(spec, pageable);
        return page.map(this::toSummaryDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ReferralDisputeDetailDto getDisputeDetail(String disputeReference, Authentication authentication) {
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);
        verifyDisputeReadAccess(dispute, authentication);
        return toDetailDto(dispute);
    }

    @Override
    @Transactional(readOnly = true)
    public DisputeEvidenceDossierDto getDisputeEvidence(String disputeReference, Authentication authentication) {
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);
        verifyDisputeReadAccess(dispute, authentication);

        ReferralSubmissionEntity submission = referralSubmissionRepository.findById(dispute.getReferralSubmissionId())
                .orElse(null);

        ReferralCampaignEntity campaign = submission != null && submission.getCampaignId() != null
                ? referralCampaignRepository.findById(submission.getCampaignId()).orElse(null)
                : null;

        ReferralCreditAwardRecordEntity award = dispute.getCreditAwardId() != null
                ? creditAwardRecordRepository.findById(dispute.getCreditAwardId()).orElse(null)
                : null;

        HirrCreditAccountPositionEntity wallet = dispute.getAccountPositionId() != null
                ? accountPositionRepository.findById(dispute.getAccountPositionId()).orElse(null)
                : null;

        List<HirrCreditLedgerTransactionDto> txDtos = Collections.emptyList();
        if (dispute.getReferralSubmissionId() != null) {
            List<HirrCreditLedgerTransactionEntity> txs = ledgerTransactionRepository.findByReferralSubmissionId(dispute.getReferralSubmissionId());
            txDtos = txs.stream().map(this::toLedgerTxDto).collect(Collectors.toList());
        }

        List<CreditReconciliationFindingDto> findingDtos = Collections.emptyList();
        if (dispute.getWalletReference() != null && !dispute.getWalletReference().isBlank()) {
            List<HirrCreditReconciliationFindingEntity> findings = reconciliationFindingRepository.findByWalletReference(dispute.getWalletReference().trim());
            findingDtos = findings.stream().map(this::toReconciliationFindingDto).collect(Collectors.toList());
        }

        List<DisputeMessageDto> messages = disputeMessageRepository.findByDisputeIdOrderByCreatedAtAsc(dispute.getId())
                .stream().map(this::toMessageDto).collect(Collectors.toList());

        List<DisputeAuditDto> audits = disputeAuditRepository.findByDisputeIdOrderByCreatedAtDesc(dispute.getId())
                .stream().map(this::toAuditDto).collect(Collectors.toList());

        HirrCreditWalletSummaryDto walletSummary = wallet != null ? toWalletSummaryDto(wallet) : null;

        return DisputeEvidenceDossierDto.builder()
                .disputeReference(dispute.getDisputeReference())
                .referralSubmissionId(dispute.getReferralSubmissionId())
                .candidateFullName(submission != null ? (submission.getCandidateFirstName() + " " + submission.getCandidateLastName()).trim() : null)
                .candidateEmail(submission != null ? submission.getCandidateEmail() : null)
                .jobId(submission != null ? submission.getJobId() : null)
                .jobTitle(submission != null ? "Job #" + submission.getJobId() : null)
                .campaignId(campaign != null ? campaign.getId() : null)
                .campaignTitle(campaign != null ? campaign.getName() : null)
                .referralLifecycleStatus(submission != null && submission.getLifecycleStatus() != null ? submission.getLifecycleStatus().name() : null)
                .referralEligibilityStatus(submission != null && submission.getEligibilityStatus() != null ? submission.getEligibilityStatus().name() : null)
                .referralSubmittedAt(submission != null ? submission.getSubmittedAt() : null)
                .creditAwardId(award != null ? award.getId() : null)
                .creditAwardReference(award != null ? award.getCreditAwardReference() : null)
                .awardLifecycleState(award != null && award.getLifecycleState() != null ? award.getLifecycleState().name() : null)
                .awardCreditQuantity(award != null ? award.getCreditQuantity() : null)
                .awardQualifyingMilestone(award != null && award.getQualifyingMilestone() != null ? award.getQualifyingMilestone().name() : null)
                .awardPolicyVersion(award != null ? award.getPolicyVersion() : null)
                .targetWalletSummary(walletSummary)
                .relatedLedgerTransactions(txDtos)
                .reconciliationFindings(findingDtos)
                .timelineMessages(messages)
                .auditHistory(audits)
                .build();
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto assignInvestigator(
            String disputeReference,
            AssignDisputeRequest request,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Investigator assignment requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (request == null || request.getAssignedToUserId() == null) {
            throw new ReferralDomainException("Assigned user ID is required");
        }

        User assignedUser = userRepository.findById(request.getAssignedToUserId())
                .orElseThrow(() -> new ReferralNotFoundException("User not found with id: " + request.getAssignedToUserId()));

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setAssignedToUserId(assignedUser.getId());
        dispute.setAssignedToEmail(assignedUser.getEmail());
        dispute.setAssignedAt(LocalDateTime.now());

        // If newly submitted, transition to UNDER_REVIEW
        DisputeStatus oldStatus = dispute.getStatus();
        if (dispute.getStatus() == DisputeStatus.SUBMITTED) {
            dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        }

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        // Record message
        String note = "Assigned to investigator " + assignedUser.getEmail() +
                (request.getAssignmentNote() != null && !request.getAssignmentNote().isBlank() ? ". Note: " + request.getAssignmentNote() : "");
        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.NOTE)
                .messageText(note)
                .build());

        // Record audit
        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.ASSIGNED,
                oldStatus.name(), saved.getStatus().name(), actorUserId, actorRole,
                "Assigned to user #" + assignedUser.getId(), assignedUser.getId().toString());

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto updateStatus(
            String disputeReference,
            UpdateDisputeStatusRequest request,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Updating dispute status requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (request == null || request.getTargetStatus() == null) {
            throw new ReferralDomainException("Target status is required");
        }

        DisputeStatus current = dispute.getStatus();
        DisputeStatus target = request.getTargetStatus();

        if (!current.canTransitionTo(target)) {
            throw new ReferralDomainException("Invalid status transition from " + current + " to " + target);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setStatus(target);
        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        String note = "Status transitioned from " + current + " to " + target +
                (request.getNotes() != null && !request.getNotes().isBlank() ? ". Notes: " + request.getNotes() : "");

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText(note)
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.STATUS_CHANGED,
                current.name(), target.name(), actorUserId, actorRole, request.getNotes(), null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto requestInformation(
            String disputeReference,
            RequestDisputeInformationRequest request,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Requesting additional information requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (request == null || request.getInformationRequested() == null || request.getInformationRequested().isBlank()) {
            throw new ReferralDomainException("Information requested details are required");
        }

        DisputeStatus oldStatus = dispute.getStatus();
        if (oldStatus == DisputeStatus.SUBMITTED) {
            dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        }
        if (!dispute.getStatus().canTransitionTo(DisputeStatus.AWAITING_INFORMATION)) {
            throw new ReferralDomainException("Cannot request information when dispute is in status: " + dispute.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setStatus(DisputeStatus.AWAITING_INFORMATION);
        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.INFORMATION_REQUEST)
                .messageText("Additional information requested: " + request.getInformationRequested() +
                        (request.getNotes() != null ? " [Notes: " + request.getNotes() + "]" : ""))
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.INFORMATION_REQUESTED,
                oldStatus.name(), DisputeStatus.AWAITING_INFORMATION.name(), actorUserId, actorRole,
                request.getInformationRequested(), null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto provideInformation(
            String disputeReference,
            ProvideDisputeInformationRequest request,
            Authentication authentication
    ) {
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);
        verifyDisputeWriteAccess(dispute, authentication);

        if (request == null || request.getResponseMessage() == null || request.getResponseMessage().isBlank()) {
            throw new ReferralDomainException("Response message is required");
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        DisputeStatus oldStatus = dispute.getStatus();
        if (oldStatus == DisputeStatus.AWAITING_INFORMATION) {
            dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        }

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.INFORMATION_RESPONSE)
                .messageText("Information provided: " + request.getResponseMessage())
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.INFORMATION_PROVIDED,
                oldStatus.name(), saved.getStatus().name(), actorUserId, actorRole,
                request.getResponseMessage(), null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto escalateDispute(
            String disputeReference,
            String notes,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Escalating dispute requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (!dispute.getStatus().canTransitionTo(DisputeStatus.ESCALATED)) {
            throw new ReferralDomainException("Cannot escalate dispute in status: " + dispute.getStatus());
        }

        DisputeStatus oldStatus = dispute.getStatus();
        dispute.setStatus(DisputeStatus.ESCALATED);

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.NOTE)
                .messageText("Dispute escalated for supervisor review. Reason: " + (notes != null ? notes : "Complex review required"))
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.ESCALATED,
                oldStatus.name(), DisputeStatus.ESCALATED.name(), actorUserId, actorRole, notes, null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto resolveDispute(
            String disputeReference,
            ResolveDisputeRequest request,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Resolving dispute requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (request == null) {
            throw new ReferralDomainException("Resolve request cannot be null");
        }
        if (request.getOutcome() == null) {
            throw new ReferralDomainException("Dispute resolution outcome is required");
        }
        if (request.getRationale() == null || request.getRationale().isBlank()) {
            throw new ReferralDomainException("Resolution rationale is required");
        }

        DisputeStatus oldStatus = dispute.getStatus();
        if (oldStatus == DisputeStatus.SUBMITTED) {
            dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        }

        DisputeStatus targetStatus = (request.getOutcome() == DisputeResolutionOutcome.ORIGINAL_DECISION_UPHELD ||
                request.getOutcome() == DisputeResolutionOutcome.REJECTED_INSUFFICIENT_EVIDENCE)
                ? DisputeStatus.REJECTED
                : DisputeStatus.RESOLVED;

        if (!dispute.getStatus().canTransitionTo(targetStatus)) {
            throw new ReferralDomainException("Cannot transition dispute from " + dispute.getStatus() + " to " + targetStatus);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setStatus(targetStatus);
        dispute.setResolutionOutcome(request.getOutcome());
        dispute.setResolutionRationale(request.getRationale());
        dispute.setResolvedByUserId(actorUserId);
        dispute.setResolvedAt(LocalDateTime.now());

        // Note: Resolving the dispute and executing a financial adjustment are strictly separated!
        if (request.isAdjustmentRequired()) {
            dispute.setAdjustmentRequired(true);
            dispute.setAdjustmentStatus(CreditAdjustmentStatus.REQUESTED);

            // If proposed adjustment details are supplied, create the adjustment entity in REQUESTED state
            if (request.getProposedCreditDelta() != null && request.getProposedCreditDelta().compareTo(BigDecimal.ZERO) > 0) {
                String adjRef = "ADJ-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

                HirrCreditAccountPositionEntity wallet = null;
                if (request.getTargetWalletReference() != null && !request.getTargetWalletReference().isBlank()) {
                    wallet = accountPositionRepository.findByAccountReference(request.getTargetWalletReference().trim()).orElse(null);
                } else if (dispute.getAccountPositionId() != null) {
                    wallet = accountPositionRepository.findById(dispute.getAccountPositionId()).orElse(null);
                }

                if (wallet != null) {
                    ReferralCreditAdjustmentEntity adj = ReferralCreditAdjustmentEntity.builder()
                            .adjustmentReference(adjRef)
                            .disputeId(dispute.getId())
                            .disputeReference(dispute.getDisputeReference())
                            .targetAccountPositionId(wallet.getId())
                            .targetWalletReference(wallet.getAccountReference())
                            .targetAccountType(wallet.getAccountType())
                            .targetUserId(wallet.getOwnerUserId())
                            .targetCompanyId(wallet.getCompanyId())
                            .adjustmentType(request.getProposedAdjustmentType() != null ? request.getProposedAdjustmentType() : CreditAdjustmentType.CORRECTIVE_CREDIT_ISSUANCE)
                            .creditDelta(request.getProposedCreditDelta())
                            .increaseBalance(request.getIncreaseBalance() != null ? request.getIncreaseBalance() : true)
                            .status(CreditAdjustmentStatus.REQUESTED)
                            .reason("Proposed from dispute resolution " + dispute.getDisputeReference() + ": " + request.getRationale())
                            .idempotencyKey("IDEM-ADJ-" + dispute.getDisputeReference() + "-" + UUID.randomUUID().toString().substring(0, 8))
                            .requestedByUserId(actorUserId)
                            .requestedByRole(actorRole)
                            .build();

                    ReferralCreditAdjustmentEntity savedAdj = creditAdjustmentRepository.save(adj);
                    dispute.setAdjustmentId(savedAdj.getId());
                    dispute.setAdjustmentReference(savedAdj.getAdjustmentReference());

                    recordAudit(dispute.getId(), dispute.getDisputeReference(), DisputeAuditAction.ADJUSTMENT_REQUESTED,
                            null, CreditAdjustmentStatus.REQUESTED.name(), actorUserId, actorRole,
                            "Corrective credit adjustment requested: " + savedAdj.getCreditDelta() + " credits", savedAdj.getAdjustmentReference());
                }
            }
        }

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText("Dispute resolved with outcome: " + request.getOutcome().getDescription() + ". Rationale: " + request.getRationale())
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.RESOLVED,
                oldStatus.name(), targetStatus.name(), actorUserId, actorRole, request.getRationale(), request.getOutcome().name());

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto rejectDispute(
            String disputeReference,
            String rationale,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Rejecting dispute requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (rationale == null || rationale.isBlank()) {
            throw new ReferralDomainException("Rejection rationale is required");
        }

        DisputeStatus oldStatus = dispute.getStatus();
        if (oldStatus == DisputeStatus.SUBMITTED) {
            dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        }

        if (!dispute.getStatus().canTransitionTo(DisputeStatus.REJECTED)) {
            throw new ReferralDomainException("Cannot reject dispute in status: " + dispute.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setStatus(DisputeStatus.REJECTED);
        dispute.setResolutionOutcome(DisputeResolutionOutcome.REJECTED_INSUFFICIENT_EVIDENCE);
        dispute.setResolutionRationale(rationale);
        dispute.setResolvedByUserId(actorUserId);
        dispute.setResolvedAt(LocalDateTime.now());

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText("Dispute rejected. Rationale: " + rationale)
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.REJECTED,
                oldStatus.name(), DisputeStatus.REJECTED.name(), actorUserId, actorRole, rationale, null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto reopenDispute(
            String disputeReference,
            ReopenDisputeRequest request,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Reopening dispute requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (request == null || request.getReopenReason() == null || request.getReopenReason().isBlank()) {
            throw new ReferralDomainException("Reopen rationale is required");
        }

        DisputeStatus oldStatus = dispute.getStatus();
        if (!oldStatus.canTransitionTo(DisputeStatus.UNDER_REVIEW)) {
            throw new ReferralDomainException("Cannot reopen dispute from status: " + oldStatus);
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        dispute.setStatus(DisputeStatus.UNDER_REVIEW);
        dispute.setReopenedCount(dispute.getReopenedCount() + 1);
        dispute.setLastReopenedAt(LocalDateTime.now());

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText("Dispute reopened for further investigation. Rationale: " + request.getReopenReason())
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.REOPENED,
                oldStatus.name(), DisputeStatus.UNDER_REVIEW.name(), actorUserId, actorRole, request.getReopenReason(), null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto withdrawDispute(
            String disputeReference,
            WithdrawDisputeRequest request,
            Authentication authentication
    ) {
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);
        verifyDisputeWriteAccess(dispute, authentication);

        if (dispute.getStatus().isTerminal() || dispute.getStatus() == DisputeStatus.RESOLVED) {
            throw new ReferralDomainException("Cannot withdraw a dispute that is already " + dispute.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        DisputeStatus oldStatus = dispute.getStatus();
        dispute.setStatus(DisputeStatus.WITHDRAWN);
        dispute.setResolutionOutcome(DisputeResolutionOutcome.DISPUTE_WITHDRAWN);
        dispute.setResolutionRationale(request != null ? request.getWithdrawalReason() : "Withdrawn by submitter");

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText("Dispute withdrawn by submitter: " + (request != null ? request.getWithdrawalReason() : "No reason specified"))
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.WITHDRAWN,
                oldStatus.name(), DisputeStatus.WITHDRAWN.name(), actorUserId, actorRole,
                request != null ? request.getWithdrawalReason() : "Withdrawn", null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ReferralDisputeDetailDto closeDispute(
            String disputeReference,
            String notes,
            Authentication authentication
    ) {
        verifyPlatformReviewAccess(authentication, "Closing dispute requires administrative authority");
        ReferralDisputeEntity dispute = findDisputeByRef(disputeReference);

        if (!dispute.getStatus().canTransitionTo(DisputeStatus.CLOSED)) {
            throw new ReferralDomainException("Cannot close dispute in status: " + dispute.getStatus());
        }

        Long actorUserId = extractActorUserId(authentication);
        String actorRole = extractActorRole(authentication);

        DisputeStatus oldStatus = dispute.getStatus();
        dispute.setStatus(DisputeStatus.CLOSED);
        dispute.setClosedByUserId(actorUserId);
        dispute.setClosedAt(LocalDateTime.now());

        ReferralDisputeEntity saved = disputeRepository.save(dispute);

        disputeMessageRepository.save(ReferralDisputeMessageEntity.builder()
                .disputeId(saved.getId())
                .senderUserId(actorUserId)
                .senderEmail(extractActorEmail(authentication))
                .senderRole(actorRole)
                .messageType(DisputeMessageType.STATUS_CHANGE_NOTE)
                .messageText("Dispute closed." + (notes != null ? " Notes: " + notes : ""))
                .build());

        recordAudit(saved.getId(), saved.getDisputeReference(), DisputeAuditAction.CLOSED,
                oldStatus.name(), DisputeStatus.CLOSED.name(), actorUserId, actorRole, notes, null);

        return toDetailDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public DisputeMetricsDto getDisputeMetrics(Authentication authentication) {
        verifyPlatformReviewAccess(authentication, "Dispute metrics access denied");

        long total = disputeRepository.count();
        long submitted = disputeRepository.countByStatus(DisputeStatus.SUBMITTED);
        long underReview = disputeRepository.countByStatus(DisputeStatus.UNDER_REVIEW);
        long awaitingInfo = disputeRepository.countByStatus(DisputeStatus.AWAITING_INFORMATION);
        long escalated = disputeRepository.countByStatus(DisputeStatus.ESCALATED);
        long resolved = disputeRepository.countByStatus(DisputeStatus.RESOLVED);
        long rejected = disputeRepository.countByStatus(DisputeStatus.REJECTED);
        long withdrawn = disputeRepository.countByStatus(DisputeStatus.WITHDRAWN);
        long closed = disputeRepository.countByStatus(DisputeStatus.CLOSED);
        long pendingAdj = disputeRepository.countPendingAdjustments();
        BigDecimal totalAdjustedCredits = creditAdjustmentRepository.sumTotalExecutedAdjustments();

        return DisputeMetricsDto.builder()
                .totalDisputes(total)
                .submittedCount(submitted)
                .underReviewCount(underReview)
                .awaitingInfoCount(awaitingInfo)
                .escalatedCount(escalated)
                .resolvedCount(resolved)
                .rejectedCount(rejected)
                .withdrawnCount(withdrawn)
                .closedCount(closed)
                .pendingAdjustmentsCount(pendingAdj)
                .totalAdjustedCredits(totalAdjustedCredits != null ? totalAdjustedCredits : BigDecimal.ZERO)
                .build();
    }

    // =========================================================================
    // Helper & Mapping Methods
    // =========================================================================

    private ReferralDisputeEntity findDisputeByRef(String disputeReference) {
        if (disputeReference == null || disputeReference.isBlank()) {
            throw new ReferralDomainException("Dispute reference is required");
        }
        return disputeRepository.findByDisputeReference(disputeReference.trim())
                .orElseThrow(() -> new ReferralNotFoundException("Referral dispute not found with reference: " + disputeReference));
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
            log.error("Failed to write dispute audit log: {}", e.getMessage());
        }
    }

    private void verifyPlatformReviewAccess(Authentication authentication, String message) {
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal principal)) {
            throw new ReferralAccessDeniedException(message);
        }
        boolean hasAdminRole = principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        boolean hasAuthority = principal.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("REFERRAL_DISPUTE_INVESTIGATE") ||
                        a.getAuthority().equals("REFERRAL_FRAUD_INVESTIGATE") ||
                        a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                        a.getAuthority().equals("ROLE_SYSTEM_ADMIN"));
        if (!hasAdminRole && !hasAuthority) {
            throw new ReferralAccessDeniedException(message);
        }
    }

    private void verifyCompanyAccess(Long companyId, Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            return;
        }
        if (!isCompanyMemberOrAdmin(companyId, authentication)) {
            throw new ReferralAccessDeniedException("Access denied: You do not have permissions for companyId #" + companyId);
        }
    }

    private void verifyDisputeReadAccess(ReferralDisputeEntity dispute, Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            return;
        }
        Long actorId = extractActorUserId(authentication);
        if (dispute.getSubmitterUserId().equals(actorId)) {
            return;
        }
        if (isCompanyMemberOrAdmin(dispute.getCompanyId(), authentication)) {
            return;
        }
        throw new ReferralAccessDeniedException("Access denied to referral dispute " + dispute.getDisputeReference());
    }

    private void verifyDisputeWriteAccess(ReferralDisputeEntity dispute, Authentication authentication) {
        if (isPlatformAdmin(authentication)) {
            return;
        }
        Long actorId = extractActorUserId(authentication);
        if (dispute.getSubmitterUserId().equals(actorId)) {
            return;
        }
        throw new ReferralAccessDeniedException("Access denied: only dispute submitter or administrator can update this dispute");
    }

    private boolean isPlatformAdmin(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN;
        }
        return false;
    }

    private boolean isCompanyMemberOrAdmin(Long companyId, Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            if (principal.getRole() == Role.SUPER_ADMIN || principal.getRole() == Role.SYSTEM_ADMIN || principal.getRole() == Role.ADMIN) {
                return true;
            }
            // Check company member roles
            return principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_COMPANY_OWNER") ||
                            a.getAuthority().equals("ROLE_COMPANY_ADMIN") ||
                            a.getAuthority().equals("ROLE_RECRUITER"));
        }
        return false;
    }

    private Long extractActorUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }

    private String extractActorEmail(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getEmail();
        }
        return null;
    }

    private String extractActorRole(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal && principal.getRole() != null) {
            return principal.getRole().name();
        }
        return "USER";
    }

    private ReferralDisputeSummaryDto toSummaryDto(ReferralDisputeEntity entity) {
        String companyName = null;
        if (entity.getCompanyId() != null) {
            Optional<Company> c = companyRepository.findById(entity.getCompanyId());
            if (c.isPresent()) companyName = c.get().getName();
        }

        long ageDays = 0;
        if (entity.getCreatedAt() != null) {
            ageDays = Duration.between(entity.getCreatedAt(), LocalDateTime.now()).toDays();
        }

        return ReferralDisputeSummaryDto.builder()
                .id(entity.getId())
                .disputeReference(entity.getDisputeReference())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .submitterUserId(entity.getSubmitterUserId())
                .submitterEmail(entity.getSubmitterEmail())
                .disputeCategory(entity.getDisputeCategory())
                .status(entity.getStatus())
                .disputeReason(entity.getDisputeReason())
                .expectedCredits(entity.getExpectedCredits())
                .actualCredits(entity.getActualCredits())
                .assignedToUserId(entity.getAssignedToUserId())
                .assignedToEmail(entity.getAssignedToEmail())
                .resolutionOutcome(entity.getResolutionOutcome())
                .adjustmentRequired(entity.getAdjustmentRequired())
                .adjustmentReference(entity.getAdjustmentReference())
                .adjustmentStatus(entity.getAdjustmentStatus())
                .ageInDays(ageDays)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReferralDisputeDetailDto toDetailDto(ReferralDisputeEntity entity) {
        String companyName = null;
        if (entity.getCompanyId() != null) {
            Optional<Company> c = companyRepository.findById(entity.getCompanyId());
            if (c.isPresent()) companyName = c.get().getName();
        }

        List<DisputeMessageDto> messages = disputeMessageRepository.findByDisputeIdOrderByCreatedAtAsc(entity.getId())
                .stream().map(this::toMessageDto).collect(Collectors.toList());

        List<DisputeAuditDto> audits = disputeAuditRepository.findByDisputeIdOrderByCreatedAtDesc(entity.getId())
                .stream().map(this::toAuditDto).collect(Collectors.toList());

        List<CreditAdjustmentDto> adjustments = creditAdjustmentRepository.findByDisputeId(entity.getId())
                .stream().map(this::toAdjustmentDto).collect(Collectors.toList());

        return ReferralDisputeDetailDto.builder()
                .id(entity.getId())
                .disputeReference(entity.getDisputeReference())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .creditAwardId(entity.getCreditAwardId())
                .creditAwardReference(entity.getCreditAwardReference())
                .walletReference(entity.getWalletReference())
                .accountPositionId(entity.getAccountPositionId())
                .companyId(entity.getCompanyId())
                .companyName(companyName)
                .submitterUserId(entity.getSubmitterUserId())
                .submitterEmail(entity.getSubmitterEmail())
                .submitterRole(entity.getSubmitterRole())
                .disputeCategory(entity.getDisputeCategory())
                .status(entity.getStatus())
                .disputeReason(entity.getDisputeReason())
                .expectedCredits(entity.getExpectedCredits())
                .actualCredits(entity.getActualCredits())
                .assignedToUserId(entity.getAssignedToUserId())
                .assignedToEmail(entity.getAssignedToEmail())
                .assignedAt(entity.getAssignedAt())
                .resolutionOutcome(entity.getResolutionOutcome())
                .resolutionRationale(entity.getResolutionRationale())
                .resolvedByUserId(entity.getResolvedByUserId())
                .resolvedAt(entity.getResolvedAt())
                .closedByUserId(entity.getClosedByUserId())
                .closedAt(entity.getClosedAt())
                .reopenedCount(entity.getReopenedCount())
                .lastReopenedAt(entity.getLastReopenedAt())
                .adjustmentRequired(entity.getAdjustmentRequired())
                .adjustmentId(entity.getAdjustmentId())
                .adjustmentReference(entity.getAdjustmentReference())
                .adjustmentStatus(entity.getAdjustmentStatus())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .messages(messages)
                .audits(audits)
                .adjustments(adjustments)
                .build();
    }

    private DisputeMessageDto toMessageDto(ReferralDisputeMessageEntity entity) {
        return DisputeMessageDto.builder()
                .id(entity.getId())
                .disputeId(entity.getDisputeId())
                .senderUserId(entity.getSenderUserId())
                .senderEmail(entity.getSenderEmail())
                .senderRole(entity.getSenderRole())
                .messageType(entity.getMessageType())
                .messageText(entity.getMessageText())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private DisputeAuditDto toAuditDto(ReferralDisputeAuditEntity entity) {
        return DisputeAuditDto.builder()
                .id(entity.getId())
                .disputeId(entity.getDisputeId())
                .disputeReference(entity.getDisputeReference())
                .action(entity.getAction())
                .previousState(entity.getPreviousState())
                .newState(entity.getNewState())
                .operatorUserId(entity.getOperatorUserId())
                .operatorRole(entity.getOperatorRole())
                .reason(entity.getReason())
                .relatedReference(entity.getRelatedReference())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private CreditAdjustmentDto toAdjustmentDto(ReferralCreditAdjustmentEntity entity) {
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

    private HirrCreditLedgerTransactionDto toLedgerTxDto(HirrCreditLedgerTransactionEntity entity) {
        return HirrCreditLedgerTransactionDto.builder()
                .id(entity.getId())
                .transactionReference(entity.getTransactionReference())
                .accountPositionId(entity.getAccountPositionId())
                .accountType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .creditAwardId(entity.getCreditAwardId())
                .creditAwardReference(entity.getCreditAwardReference())
                .referralSubmissionId(entity.getReferralSubmissionId())
                .transactionType(entity.getTransactionType())
                .sourceType(entity.getSourceType())
                .creditQuantity(entity.getCreditQuantity())
                .signedCreditDelta(entity.getSignedCreditDelta())
                .availableBefore(entity.getAvailableBefore())
                .availableAfter(entity.getAvailableAfter())
                .pendingBefore(entity.getPendingBefore())
                .pendingAfter(entity.getPendingAfter())
                .reservedBefore(entity.getReservedBefore())
                .reservedAfter(entity.getReservedAfter())
                .reason(entity.getReason())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private CreditReconciliationFindingDto toReconciliationFindingDto(HirrCreditReconciliationFindingEntity entity) {
        return CreditReconciliationFindingDto.builder()
                .id(entity.getId())
                .findingReference(entity.getFindingReference())
                .category(entity.getCategory())
                .severity(entity.getSeverity())
                .resolutionStatus(entity.getResolutionStatus())
                .description(entity.getDescription())
                .walletReference(entity.getWalletReference())
                .expectedCredits(entity.getExpectedCredits())
                .actualCredits(entity.getActualCredits())
                .creditDiscrepancyDelta(entity.getCreditDiscrepancyDelta())
                .build();
    }

    private HirrCreditWalletSummaryDto toWalletSummaryDto(HirrCreditAccountPositionEntity entity) {
        return HirrCreditWalletSummaryDto.builder()
                .walletId(entity.getId())
                .walletReference(entity.getAccountReference())
                .ownerType(entity.getAccountType())
                .ownerUserId(entity.getOwnerUserId())
                .companyId(entity.getCompanyId())
                .walletStatus(entity.getWalletStatus())
                .availableCredits(entity.getAvailableCredits())
                .pendingCredits(entity.getPendingCredits())
                .reservedCredits(entity.getReservedCredits())
                .redeemedCredits(entity.getRedeemedCredits())
                .reversedCredits(entity.getReversedCredits())
                .expiredCredits(entity.getExpiredCredits())
                .unrecoveredRedeemedCredits(entity.getUnrecoveredRedeemedCredits())
                .build();
    }
}
