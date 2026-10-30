package com.hyrrapp.modules.recruitment.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.billing.entity.BillingAccountEntity;
import com.hyrrapp.modules.billing.entitlement.EntitlementEvaluationService;
import com.hyrrapp.modules.billing.exception.FeatureNotEntitledException;
import com.hyrrapp.modules.billing.repository.BillingAccountRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.evaluation.dto.EvaluationSummaryContract;
import com.hyrrapp.modules.evaluation.entity.EvaluationCompletenessStatus;
import com.hyrrapp.modules.evaluation.service.InterviewEvaluationEngine;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.HiringDecision;
import com.hyrrapp.modules.recruitment.entity.HiringDecisionAction;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionActionRepository;
import com.hyrrapp.modules.recruitment.repository.HiringDecisionRepository;
import com.hyrrapp.modules.recruitment.service.HiringDecisionEngine;
import com.hyrrapp.modules.superadmin.entity.AuditCategory;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.SuperAdminAuditLog;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class HiringDecisionEngineImpl implements HiringDecisionEngine {

    private final HiringDecisionRepository hiringDecisionRepository;
    private final HiringDecisionActionRepository hiringDecisionActionRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;
    private final ObjectProvider<InterviewEvaluationEngine> interviewEvaluationEngineProvider;
    private final ObjectProvider<InterviewRepository> interviewRepositoryProvider;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider;
    private final ObjectProvider<EntitlementEvaluationService> entitlementEvaluationServiceProvider;
    private final ObjectProvider<BillingAccountRepository> billingAccountRepositoryProvider;
    @Autowired(required = false)
    @Setter
    private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public HiringDecisionEngineImpl(
            HiringDecisionRepository hiringDecisionRepository,
            HiringDecisionActionRepository hiringDecisionActionRepository,
            JobApplicationRepository jobApplicationRepository,
            JobPostingRepository jobPostingRepository,
            UserRepository userRepository,
            CompanyMemberRepository companyMemberRepository,
            CompanyAccessPolicyService companyAccessPolicyService,
            ApplicationLifecycleEngine applicationLifecycleEngine,
            ObjectProvider<InterviewEvaluationEngine> interviewEvaluationEngineProvider,
            ObjectProvider<InterviewRepository> interviewRepositoryProvider,
            ObjectProvider<NotificationService> notificationServiceProvider,
            ObjectProvider<SuperAdminAuditLogRepository> auditLogRepositoryProvider
    ) {
        this(
                hiringDecisionRepository,
                hiringDecisionActionRepository,
                jobApplicationRepository,
                jobPostingRepository,
                userRepository,
                companyMemberRepository,
                companyAccessPolicyService,
                applicationLifecycleEngine,
                interviewEvaluationEngineProvider,
                interviewRepositoryProvider,
                notificationServiceProvider,
                auditLogRepositoryProvider,
                null,
                null
        );
    }

    private User getAuthenticatedUser(String username) {
        User user = userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist"));

        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot view or perform hiring decisions");
        }
        return user;
    }

    private boolean isCompanyApprover(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        return memberships.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .anyMatch(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN);
    }

    private String resolveActorRoleName(User user, Long companyId) {
        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            return user.getRole().name();
        }
        return companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .filter(m -> m.getCompany() != null && m.getCompany().getId().equals(companyId))
                .map(m -> m.getRole().name())
                .findFirst()
                .orElse(user.getRole() != null ? user.getRole().name() : "RECRUITER");
    }

    @Override
    @Transactional(readOnly = true)
    public DecisionEligibilityResponse evaluateEligibility(Long companyId, Long applicationId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        List<String> blockers = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<String> permittedActions = new ArrayList<>();

        ApplicationStatus status = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;

        // 1. Terminal state check
        if (status.isTerminal()) {
            blockers.add("Application is in immutable terminal state: " + status);
        } else if (status != ApplicationStatus.INTERVIEW && status != ApplicationStatus.SHORTLISTED) {
            warnings.add("Application is in status " + status + ". Progression to offer typically requires INTERVIEW stage.");
        }

        // 2. Module 23 Interview Evaluation completeness check
        boolean evaluationsComplete = true;
        int completedInterviews = 0;
        int totalInterviews = 0;
        BigDecimal aggregateScore = null;
        String consensusRecommendation = null;

        InterviewRepository interviewRepo = interviewRepositoryProvider.getIfAvailable();
        InterviewEvaluationEngine evalEngine = interviewEvaluationEngineProvider.getIfAvailable();

        if (interviewRepo != null) {
            List<Interview> interviews = interviewRepo.findByCompanyIdAndApplicationId(companyId, applicationId);
            totalInterviews = interviews.size();

            if (totalInterviews > 0 && evalEngine != null) {
                List<BigDecimal> scores = new ArrayList<>();
                for (Interview interview : interviews) {
                    try {
                        EvaluationSummaryContract summary = evalEngine.getEvaluationSummaryForHiringDecision(interview.getId(), user.getId());
                        if (summary != null) {
                            if (Boolean.TRUE.equals(summary.getIsComplete())) {
                                completedInterviews++;
                                if (summary.getAggregateScore() != null) {
                                    scores.add(summary.getAggregateScore());
                                }
                                if (summary.getConsensusRecommendation() != null) {
                                    consensusRecommendation = summary.getConsensusRecommendation().name();
                                }
                            } else {
                                evaluationsComplete = false;
                                warnings.add("Interview round '" + (summary.getRoundName() != null ? summary.getRoundName() : "Round #" + interview.getId()) +
                                        "' evaluations are incomplete (" + summary.getSubmittedEvaluationCount() + "/" + summary.getRequiredEvaluationCount() + " submitted).");
                            }
                        }
                    } catch (Exception e) {
                        log.debug("Evaluation summary unavailable for interview ID {}: {}", interview.getId(), e.getMessage());
                    }
                }

                if (!scores.isEmpty()) {
                    BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                    aggregateScore = sum.divide(BigDecimal.valueOf(scores.size()), 2, java.math.RoundingMode.HALF_UP);
                }
            } else if (status == ApplicationStatus.INTERVIEW && totalInterviews == 0) {
                warnings.add("No interview rounds have been scheduled or recorded for this application.");
            }
        }

        // 3. Existing active decision check
        Optional<HiringDecision> activeDecisionOpt = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId);
        boolean existingActive = activeDecisionOpt.isPresent();
        Long activeDecisionId = null;
        String activeDecisionStatus = null;

        if (existingActive) {
            HiringDecision active = activeDecisionOpt.get();
            activeDecisionId = active.getId();
            activeDecisionStatus = active.getWorkflowStatus() != null ? active.getWorkflowStatus().name() : active.getDecision().name();

            if (active.getWorkflowStatus() == HiringDecisionWorkflowStatus.PENDING_APPROVAL) {
                warnings.add("An active decision request (ID #" + active.getId() + ") is currently pending approval.");
                permittedActions.add("SUPERSEDE");
                if (isCompanyApprover(user, companyId)) {
                    permittedActions.add("APPROVE");
                    permittedActions.add("REJECT");
                    permittedActions.add("RETURN_FOR_REVISION");
                }
            } else if (active.getWorkflowStatus() == HiringDecisionWorkflowStatus.APPROVED) {
                warnings.add("An approved hiring decision (ID #" + active.getId() + ") is already on record.");
                permittedActions.add("SUPERSEDE");
            } else if (active.getWorkflowStatus() == HiringDecisionWorkflowStatus.DRAFT) {
                permittedActions.add("SUBMIT");
                permittedActions.add("UPDATE_DRAFT");
            } else if (active.getWorkflowStatus() == HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION) {
                warnings.add("The previous decision was returned for revision: " + (active.getApprovalNotes() != null ? active.getApprovalNotes() : "See notes"));
                permittedActions.add("RESUBMIT");
            }
        } else if (!status.isTerminal()) {
            permittedActions.add("DRAFT");
            permittedActions.add("SUBMIT");
        }

        boolean isApprover = isCompanyApprover(user, companyId);
        boolean requiresApproval = !isApprover;

        boolean isEligible = blockers.isEmpty();

        return DecisionEligibilityResponse.builder()
                .applicationId(applicationId)
                .companyId(companyId)
                .currentStatus(status)
                .isEligible(isEligible)
                .blockingReasons(blockers)
                .warnings(warnings)
                .evaluationsComplete(evaluationsComplete)
                .completedInterviewCount(completedInterviews)
                .totalInterviewCount(totalInterviews)
                .aggregateEvaluationScore(aggregateScore)
                .consensusRecommendation(consensusRecommendation)
                .existingActiveDecision(existingActive)
                .activeDecisionId(activeDecisionId)
                .activeDecisionStatus(activeDecisionStatus)
                .requiresApproval(requiresApproval)
                .permittedActions(permittedActions)
                .build();
    }

    @Override
    @Transactional
    public HiringDecisionDto saveDraft(Long companyId, HiringDecisionRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobApplication application = jobApplicationRepository.findByIdForUpdate(request.getApplicationId())
                .or(() -> jobApplicationRepository.findById(request.getApplicationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        if (application.getStatus().isTerminal()) {
            throw new BadRequestException("Application is in terminal state " + application.getStatus() + " and cannot be modified.");
        }

        HiringDecision decision = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId())
                .filter(d -> d.getWorkflowStatus() == HiringDecisionWorkflowStatus.DRAFT)
                .orElse(HiringDecision.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .companyId(companyId)
                        .decisionMakerId(user.getId())
                        .decisionMakerName(user.getName() != null ? user.getName() : user.getEmail())
                        .build());

        decision.setDecision(request.getDecision() != null ? request.getDecision() : HiringDecisionStatus.PENDING_REVIEW);
        decision.setDecisionType(request.getDecisionType() != null ? request.getDecisionType() : mapStatusToType(request.getDecision()));
        decision.setWorkflowStatus(HiringDecisionWorkflowStatus.DRAFT);
        decision.setApprovalStatus(ApprovalStatus.NOT_REQUIRED);
        decision.setRecommendation(request.getRecommendation());
        decision.setRationale(request.getRationale());
        decision.setNotes(request.getNotes());
        decision.setRequiresApproval(true);
        decision.setApproverId(request.getApproverId());
        decision.setRecommendedSalary(request.getRecommendedSalary());
        decision.setRecommendedCurrency(request.getRecommendedCurrency());
        decision.setRecommendedTitle(request.getRecommendedTitle());

        HiringDecision saved = hiringDecisionRepository.save(decision);

        recordAction(saved.getId(), HiringDecisionActionType.DRAFT_CREATED, user, companyId, null, "DRAFT", "Draft saved by " + user.getEmail());

        log.info("Saved hiring decision draft ID {} for application ID {} by user {}", saved.getId(), application.getId(), user.getEmail());
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HiringDecisionDto submitDecision(Long companyId, HiringDecisionRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        JobApplication application = jobApplicationRepository.findByIdForUpdate(request.getApplicationId())
                .or(() -> jobApplicationRepository.findById(request.getApplicationId()))
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + request.getApplicationId()));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        if (application.getStatus().isTerminal()) {
            throw new BadRequestException("Application is in terminal state " + application.getStatus() + " and cannot receive hiring decisions.");
        }

        // Check if an un-superseded active decision is already pending or approved
        Optional<HiringDecision> existingActive = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(application.getId());
        if (existingActive.isPresent()) {
            HiringDecision existing = existingActive.get();
            if (existing.getWorkflowStatus() == HiringDecisionWorkflowStatus.PENDING_APPROVAL) {
                throw new BadRequestException("An active hiring decision request (ID #" + existing.getId() + ") is already pending approval. Use supersede to submit a replacement.");
            }
            if (existing.getWorkflowStatus() == HiringDecisionWorkflowStatus.APPROVED) {
                throw new BadRequestException("An approved hiring decision (ID #" + existing.getId() + ") is already active. Use supersede to revise it.");
            }
        }

        boolean approver = isCompanyApprover(user, companyId);
        boolean requiresApproval = Boolean.TRUE.equals(request.getRequiresApproval()) || !approver;

        if (requiresApproval) {
            assertDecisionApprovalEntitlement(companyId);
        }

        ApprovalStatus approvalStatus = requiresApproval ? ApprovalStatus.PENDING_APPROVAL : ApprovalStatus.APPROVED;
        HiringDecisionWorkflowStatus workflowStatus = requiresApproval ? HiringDecisionWorkflowStatus.PENDING_APPROVAL : HiringDecisionWorkflowStatus.APPROVED;
        LocalDateTime decidedAt = requiresApproval ? null : LocalDateTime.now();

        HiringDecision decision = existingActive
                .filter(d -> d.getWorkflowStatus() == HiringDecisionWorkflowStatus.DRAFT || d.getWorkflowStatus() == HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION)
                .orElse(HiringDecision.builder()
                        .applicationId(application.getId())
                        .jobId(application.getJobId())
                        .companyId(companyId)
                        .decisionMakerId(user.getId())
                        .decisionMakerName(user.getName() != null ? user.getName() : user.getEmail())
                        .build());

        // Snapshot Module 23 Evaluation Evidence
        populateEvaluationEvidenceSnapshot(decision, application.getId(), companyId, user.getId());

        decision.setDecision(request.getDecision());
        decision.setDecisionType(request.getDecisionType() != null ? request.getDecisionType() : mapStatusToType(request.getDecision()));
        decision.setWorkflowStatus(workflowStatus);
        decision.setRecommendation(request.getRecommendation());
        decision.setRationale(request.getRationale());
        decision.setNotes(request.getNotes());
        decision.setRequiresApproval(requiresApproval);
        decision.setApprovalStatus(approvalStatus);
        decision.setApproverId(request.getApproverId());
        decision.setSubmittedAt(LocalDateTime.now());
        decision.setSubmittedByUserId(user.getId());
        decision.setDecidedAt(decidedAt);
        decision.setRecommendedSalary(request.getRecommendedSalary());
        decision.setRecommendedCurrency(request.getRecommendedCurrency());
        decision.setRecommendedTitle(request.getRecommendedTitle());

        if (!requiresApproval) {
            decision.setApprovedAt(LocalDateTime.now());
            decision.setApproverId(user.getId());
            decision.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            decision.setApprovalNotes("Auto-approved by authorized company authority (" + user.getEmail() + ")");
        }

        HiringDecision saved = hiringDecisionRepository.save(decision);

        emitOutboxEvent(EventType.HIRING_DECISION_RECORDED, saved, user, companyId);

        recordAction(saved.getId(), HiringDecisionActionType.SUBMITTED, user, companyId,
                null, workflowStatus.name(), "Decision submitted with outcome: " + request.getDecision());

        // If auto-approved, execute canonical lifecycle transition via Module 14
        if (!requiresApproval) {
            recordAction(saved.getId(), HiringDecisionActionType.APPROVED, user, companyId,
                    HiringDecisionWorkflowStatus.PENDING_APPROVAL.name(), HiringDecisionWorkflowStatus.APPROVED.name(),
                    "Auto-approved by authorized executive");

            executeCanonicalLifecycleTransition(application, request.getDecision(), request.getRationale(), user, companyId, saved.getId());
            emitOutboxEvent(EventType.HIRING_DECISION_APPROVED, saved, user, companyId);
        }

        dispatchSubmissionNotification(saved, application, user, requiresApproval, request.getApproverId());
        recordAuditLog("SUBMIT_HIRING_DECISION", companyId, "JOB_APPLICATION", application.getId(), user,
                "Hiring decision submitted: decision=" + request.getDecision() + ", requiresApproval=" + requiresApproval);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HiringDecisionDto approveDecision(Long companyId, Long decisionId, HiringApprovalRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can approve hiring decisions");
        }

        assertDecisionApprovalEntitlement(companyId);

        HiringDecision decision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(decision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        if (Boolean.TRUE.equals(decision.getIsSuperseded())) {
            throw new BadRequestException("Cannot approve a superseded hiring decision");
        }

        if (decision.getWorkflowStatus() != HiringDecisionWorkflowStatus.PENDING_APPROVAL) {
            if (decision.getWorkflowStatus() == HiringDecisionWorkflowStatus.APPROVED) {
                return mapToDto(decision); // Idempotent
            }
            throw new BadRequestException("Decision is not in approvable status. Current status: " + decision.getWorkflowStatus());
        }

        // Separation of duties enforcement: Submitter cannot approve their own decision unless Super Admin
        if (Boolean.TRUE.equals(decision.getRequiresApproval())
                && decision.getDecisionMakerId() != null
                && decision.getDecisionMakerId().equals(user.getId())
                && user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new BadRequestException("Separation of duties violation: Decision author cannot approve their own hiring decision.");
        }

        JobApplication application = jobApplicationRepository.findById(decision.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + decision.getApplicationId()));

        boolean approved = Boolean.TRUE.equals(request.getApproved());
        String previousStatus = decision.getWorkflowStatus().name();

        if (approved) {
            decision.setApprovalStatus(ApprovalStatus.APPROVED);
            decision.setWorkflowStatus(HiringDecisionWorkflowStatus.APPROVED);
            decision.setApprovedAt(LocalDateTime.now());
            decision.setApproverId(user.getId());
            decision.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            decision.setApprovalNotes(request.getApprovalNotes());
            decision.setDecidedAt(LocalDateTime.now());

            HiringDecision saved = hiringDecisionRepository.save(decision);

            emitOutboxEvent(EventType.HIRING_DECISION_APPROVED, saved, user, companyId);

            recordAction(saved.getId(), HiringDecisionActionType.APPROVED, user, companyId,
                    previousStatus, HiringDecisionWorkflowStatus.APPROVED.name(), request.getApprovalNotes());

            // Execute canonical lifecycle transition via Module 14
            executeCanonicalLifecycleTransition(application, decision.getDecision(), decision.getRationale(), user, companyId, saved.getId());

            dispatchApprovalNotification(saved, application, user, true);
            recordAuditLog("APPROVE_HIRING_DECISION", companyId, "HIRING_DECISION", decisionId, user,
                    "Hiring decision approved: notes=" + request.getApprovalNotes());

            return mapToDto(saved);
        } else {
            // Reject the decision request without auto-rejecting the candidate application
            decision.setApprovalStatus(ApprovalStatus.REJECTED);
            decision.setWorkflowStatus(HiringDecisionWorkflowStatus.REJECTED);
            decision.setApprovalNotes(request.getApprovalNotes());

            HiringDecision saved = hiringDecisionRepository.save(decision);

            recordAction(saved.getId(), HiringDecisionActionType.REJECTED, user, companyId,
                    previousStatus, HiringDecisionWorkflowStatus.REJECTED.name(), request.getApprovalNotes());

            dispatchApprovalNotification(saved, application, user, false);
            recordAuditLog("REJECT_HIRING_DECISION_REQUEST", companyId, "HIRING_DECISION", decisionId, user,
                    "Hiring decision request rejected by reviewer: notes=" + request.getApprovalNotes());

            return mapToDto(saved);
        }
    }

    @Override
    @Transactional
    public HiringDecisionDto rejectDecisionRequest(Long companyId, Long decisionId, String reason, String username) {
        return approveDecision(companyId, decisionId, HiringApprovalRequest.builder()
                .approved(false)
                .approvalNotes(reason != null ? reason : "Decision request rejected by approver")
                .build(), username);
    }

    @Override
    @Transactional
    public HiringDecisionDto returnForRevision(Long companyId, Long decisionId, String reason, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can return hiring decisions for revision");
        }

        HiringDecision decision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(decision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        if (Boolean.TRUE.equals(decision.getIsSuperseded())) {
            throw new BadRequestException("Cannot return a superseded hiring decision");
        }

        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("Revision instructions and reason are required");
        }

        String previousStatus = decision.getWorkflowStatus() != null ? decision.getWorkflowStatus().name() : "UNKNOWN";

        decision.setWorkflowStatus(HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION);
        decision.setDecision(HiringDecisionStatus.ADDITIONAL_REVIEW_REQUIRED);
        decision.setApprovalStatus(ApprovalStatus.PENDING_APPROVAL);
        decision.setApprovalNotes(reason);

        HiringDecision saved = hiringDecisionRepository.save(decision);

        recordAction(saved.getId(), HiringDecisionActionType.RETURNED_FOR_REVISION, user, companyId,
                previousStatus, HiringDecisionWorkflowStatus.RETURNED_FOR_REVISION.name(), reason);

        JobApplication application = jobApplicationRepository.findById(decision.getApplicationId()).orElse(null);
        if (application != null) {
            dispatchApprovalNotification(saved, application, user, false);
        }

        recordAuditLog("RETURN_HIRING_DECISION", companyId, "HIRING_DECISION", decisionId, user,
                "Hiring decision returned for revision: reason=" + reason);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public HiringDecisionDto supersedeDecision(Long companyId, Long decisionId, HiringDecisionRequest newRequest, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        HiringDecision oldDecision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(oldDecision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        if (Boolean.TRUE.equals(oldDecision.getIsSuperseded())) {
            throw new BadRequestException("Decision ID #" + decisionId + " is already superseded.");
        }

        JobApplication application = jobApplicationRepository.findById(oldDecision.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + oldDecision.getApplicationId()));

        if (application.getStatus().isTerminal()) {
            throw new BadRequestException("Application is in terminal state " + application.getStatus() + " and cannot be revised.");
        }

        boolean approver = isCompanyApprover(user, companyId);
        boolean requiresApproval = Boolean.TRUE.equals(newRequest.getRequiresApproval()) || !approver;

        ApprovalStatus approvalStatus = requiresApproval ? ApprovalStatus.PENDING_APPROVAL : ApprovalStatus.APPROVED;
        HiringDecisionWorkflowStatus workflowStatus = requiresApproval ? HiringDecisionWorkflowStatus.PENDING_APPROVAL : HiringDecisionWorkflowStatus.APPROVED;

        HiringDecision newDecision = HiringDecision.builder()
                .applicationId(application.getId())
                .jobId(application.getJobId())
                .companyId(companyId)
                .decisionMakerId(user.getId())
                .decisionMakerName(user.getName() != null ? user.getName() : user.getEmail())
                .decision(newRequest.getDecision())
                .decisionType(newRequest.getDecisionType() != null ? newRequest.getDecisionType() : mapStatusToType(newRequest.getDecision()))
                .workflowStatus(workflowStatus)
                .recommendation(newRequest.getRecommendation())
                .rationale(newRequest.getRationale())
                .notes(newRequest.getNotes())
                .requiresApproval(requiresApproval)
                .approvalStatus(approvalStatus)
                .approverId(newRequest.getApproverId())
                .submittedAt(LocalDateTime.now())
                .submittedByUserId(user.getId())
                .supersededDecisionId(oldDecision.getId())
                .isSuperseded(false)
                .recommendedSalary(newRequest.getRecommendedSalary())
                .recommendedCurrency(newRequest.getRecommendedCurrency())
                .recommendedTitle(newRequest.getRecommendedTitle())
                .build();

        populateEvaluationEvidenceSnapshot(newDecision, application.getId(), companyId, user.getId());

        if (!requiresApproval) {
            newDecision.setApprovedAt(LocalDateTime.now());
            newDecision.setApproverId(user.getId());
            newDecision.setApproverName(user.getName() != null ? user.getName() : user.getEmail());
            newDecision.setDecidedAt(LocalDateTime.now());
        }

        HiringDecision savedNew = hiringDecisionRepository.save(newDecision);

        // Mark old decision superseded
        oldDecision.setIsSuperseded(true);
        oldDecision.setSupersededById(savedNew.getId());
        oldDecision.setWorkflowStatus(HiringDecisionWorkflowStatus.SUPERSEDED);
        hiringDecisionRepository.save(oldDecision);

        recordAction(oldDecision.getId(), HiringDecisionActionType.SUPERSEDED, user, companyId,
                oldDecision.getDecision().name(), HiringDecisionWorkflowStatus.SUPERSEDED.name(),
                "Superseded by revised decision ID #" + savedNew.getId());

        recordAction(savedNew.getId(), HiringDecisionActionType.SUBMITTED, user, companyId,
                null, workflowStatus.name(), "Replacement decision submitted; replaces ID #" + oldDecision.getId());

        if (!requiresApproval) {
            recordAction(savedNew.getId(), HiringDecisionActionType.APPROVED, user, companyId,
                    HiringDecisionWorkflowStatus.PENDING_APPROVAL.name(), HiringDecisionWorkflowStatus.APPROVED.name(),
                    "Auto-approved by authorized executive");

            executeCanonicalLifecycleTransition(application, newRequest.getDecision(), newRequest.getRationale(), user, companyId, savedNew.getId());
        }

        log.info("Superseded hiring decision ID {} with new decision ID {} by {}", oldDecision.getId(), savedNew.getId(), user.getEmail());
        return mapToDto(savedNew);
    }

    @Override
    @Transactional
    public HiringDecisionDto overrideDecision(Long companyId, Long decisionId, HiringDecisionOverrideRequest request, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB");

        if (!isCompanyApprover(user, companyId)) {
            throw new UnauthorizedException("Access denied: only Company Owners or Admins can override hiring decisions");
        }

        assertDecisionApprovalEntitlement(companyId);

        HiringDecision decision = hiringDecisionRepository.findById(decisionId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        if (!companyId.equals(decision.getCompanyId())) {
            throw new UnauthorizedException("Access denied: decision does not belong to specified company");
        }

        if (request.getOverrideReason() == null || request.getOverrideReason().isBlank()) {
            throw new BadRequestException("Documented override reason is required");
        }

        JobApplication application = jobApplicationRepository.findById(decision.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + decision.getApplicationId()));

        String originalDecisionStr = decision.getDecision() != null ? decision.getDecision().name() : "NONE";

        decision.setIsOverride(true);
        decision.setOriginalDecision(originalDecisionStr);
        decision.setOverrideReason(request.getOverrideReason());
        decision.setOverrideActorId(user.getId());
        decision.setDecision(request.getNewDecision());
        decision.setDecisionType(mapStatusToType(request.getNewDecision()));
        decision.setApprovalStatus(ApprovalStatus.APPROVED);
        decision.setWorkflowStatus(HiringDecisionWorkflowStatus.APPROVED);
        decision.setDecidedAt(LocalDateTime.now());
        decision.setApprovedAt(LocalDateTime.now());
        decision.setApproverId(user.getId());
        decision.setApproverName(user.getName() != null ? user.getName() : user.getEmail());

        if (request.getNotes() != null) {
            decision.setNotes((decision.getNotes() != null ? decision.getNotes() + "\n" : "") +
                    "[Executive Override by " + user.getEmail() + "]: " + request.getNotes());
        }

        HiringDecision saved = hiringDecisionRepository.save(decision);

        recordAction(saved.getId(), HiringDecisionActionType.OVERRIDDEN, user, companyId,
                originalDecisionStr, request.getNewDecision().name(), "Executive override: " + request.getOverrideReason());

        executeCanonicalLifecycleTransition(application, request.getNewDecision(), "Override: " + request.getOverrideReason(), user, companyId, saved.getId());

        recordAuditLog("OVERRIDE_HIRING_DECISION", companyId, "HIRING_DECISION", decisionId, user,
                "Executive override applied: from=" + originalDecisionStr + " to=" + request.getNewDecision() + ", reason=" + request.getOverrideReason());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public HiringDecisionDto getDecisionById(Long companyId, Long decisionId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        HiringDecision decision = hiringDecisionRepository.findByIdAndCompanyId(decisionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        return mapToDto(decision);
    }

    @Override
    @Transactional(readOnly = true)
    public HiringDecisionDto getActiveDecisionForApplication(Long companyId, Long applicationId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        HiringDecision decision = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("No active hiring decision found for application ID: " + applicationId));

        return mapToDto(decision);
    }

    @Override
    @Transactional(readOnly = true)
    public List<HiringDecisionActionDto> getDecisionHistory(Long companyId, Long decisionId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        HiringDecision decision = hiringDecisionRepository.findByIdAndCompanyId(decisionId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Hiring decision not found with id: " + decisionId));

        List<HiringDecisionAction> actions = hiringDecisionActionRepository.findByDecisionIdOrderByCreatedAtAsc(decision.getId());
        return actions.stream().map(this::mapActionToDto).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<HiringDecisionDto> getPendingApprovals(Long companyId, Pageable pageable, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        Page<HiringDecision> page = hiringDecisionRepository.findByCompanyIdAndWorkflowStatus(companyId, HiringDecisionWorkflowStatus.PENDING_APPROVAL, pageable);
        return PageResponse.of(page.map(this::mapToDto));
    }

    @Override
    @Transactional(readOnly = true)
    public OfferEligibilityResponse getOfferEligibility(Long companyId, Long applicationId, String username) {
        User user = getAuthenticatedUser(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found with id: " + applicationId));

        if (!companyId.equals(application.getCompanyId())) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        List<String> ineligibilityReasons = new ArrayList<>();

        if (application.getStatus() != ApplicationStatus.OFFER) {
            ineligibilityReasons.add("Application status is '" + application.getStatus() + "'; must be in 'OFFER' status to generate offer.");
        }

        Optional<HiringDecision> activeDecisionOpt = hiringDecisionRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(applicationId);
        HiringDecision decision = null;

        if (activeDecisionOpt.isEmpty()) {
            ineligibilityReasons.add("No hiring decision record found on file for this application.");
        } else {
            decision = activeDecisionOpt.get();
            if (decision.getWorkflowStatus() != HiringDecisionWorkflowStatus.APPROVED) {
                ineligibilityReasons.add("Hiring decision ID #" + decision.getId() + " is not approved (status: " + decision.getWorkflowStatus() + ").");
            }
            if (decision.getDecision() != HiringDecisionStatus.APPROVED) {
                ineligibilityReasons.add("Hiring decision outcome is '" + decision.getDecision() + "' instead of APPROVED.");
            }
        }

        JobPosting job = jobPostingRepository.findById(application.getJobId()).orElse(null);

        boolean eligible = ineligibilityReasons.isEmpty();

        return OfferEligibilityResponse.builder()
                .applicationId(application.getId())
                .companyId(companyId)
                .candidateId(application.getUser() != null ? application.getUser().getId() : null)
                .candidateName(application.getCandidateNameSnapshot() != null ? application.getCandidateNameSnapshot() :
                        (application.getUser() != null ? application.getUser().getName() : "Candidate"))
                .candidateEmail(application.getCandidateEmailSnapshot() != null ? application.getCandidateEmailSnapshot() :
                        (application.getUser() != null ? application.getUser().getEmail() : null))
                .jobId(application.getJobId())
                .jobTitle(job != null ? job.getTitle() : "Position #" + application.getJobId())
                .decisionId(decision != null ? decision.getId() : null)
                .decisionStatus(decision != null && decision.getWorkflowStatus() != null ? decision.getWorkflowStatus().name() : null)
                .isEligibleForOffer(eligible)
                .recommendedSalary(decision != null ? decision.getRecommendedSalary() : null)
                .recommendedCurrency(decision != null ? decision.getRecommendedCurrency() : null)
                .recommendedTitle(decision != null ? decision.getRecommendedTitle() : null)
                .decisionMakerId(decision != null ? decision.getDecisionMakerId() : null)
                .decisionMakerName(decision != null ? decision.getDecisionMakerName() : null)
                .approverId(decision != null ? decision.getApproverId() : null)
                .approverName(decision != null ? decision.getApproverName() : null)
                .approvedAt(decision != null ? decision.getApprovedAt() : null)
                .ineligibilityReasons(ineligibilityReasons)
                .build();
    }

    // ─── PRIVATE HELPERS ───

    private void executeCanonicalLifecycleTransition(JobApplication application, HiringDecisionStatus decision,
                                                     String rationale, User actor, Long companyId, Long decisionId) {
        ApplicationStatus previousStatus = application.getStatus() != null ? application.getStatus() : ApplicationStatus.APPLIED;
        ApplicationStatus targetStatus = null;

        if (decision == HiringDecisionStatus.APPROVED) {
            targetStatus = ApplicationStatus.OFFER;
        } else if (decision == HiringDecisionStatus.REJECTED) {
            targetStatus = ApplicationStatus.REJECTED;
        }

        if (targetStatus != null && targetStatus != previousStatus) {
            String actorRole = resolveActorRoleName(actor, companyId);
            ApplicationTransitionCommand command = ApplicationTransitionCommand.builder()
                    .applicationId(application.getId())
                    .targetStatus(targetStatus)
                    .reason("Hiring decision executed: " + decision + (rationale != null ? " (" + rationale + ")" : ""))
                    .notes("Authorized by " + actor.getEmail() + " (Decision ID #" + decisionId + ")")
                    .actorEmail(actor.getEmail())
                    .actorRole(actorRole)
                    .build();

            // Canonical Module 14 lifecycle transition
            applicationLifecycleEngine.executeTransition(command);

            recordAction(decisionId, HiringDecisionActionType.LIFECYCLE_TRANSITION_APPLIED, actor, companyId,
                    previousStatus.name(), targetStatus.name(), "Application transitioned to " + targetStatus + " via Module 14");
        }
    }

    private void populateEvaluationEvidenceSnapshot(HiringDecision decision, Long applicationId, Long companyId, Long userId) {
        InterviewRepository interviewRepo = interviewRepositoryProvider.getIfAvailable();
        InterviewEvaluationEngine evalEngine = interviewEvaluationEngineProvider.getIfAvailable();

        if (interviewRepo != null && evalEngine != null) {
            try {
                List<Interview> interviews = interviewRepo.findByCompanyIdAndApplicationId(companyId, applicationId);
                List<Map<String, Object>> evidenceList = new ArrayList<>();
                List<BigDecimal> scores = new ArrayList<>();
                String consensus = null;

                for (Interview interview : interviews) {
                    EvaluationSummaryContract summary = evalEngine.getEvaluationSummaryForHiringDecision(interview.getId(), userId);
                    if (summary != null) {
                        Map<String, Object> map = new LinkedHashMap<>();
                        map.put("interviewId", interview.getId());
                        map.put("roundName", summary.getRoundName());
                        map.put("roundType", summary.getRoundType());
                        map.put("isComplete", summary.getIsComplete());
                        map.put("aggregateScore", summary.getAggregateScore());
                        map.put("recommendation", summary.getConsensusRecommendation());
                        evidenceList.add(map);

                        if (summary.getAggregateScore() != null) {
                            scores.add(summary.getAggregateScore());
                        }
                        if (summary.getConsensusRecommendation() != null) {
                            consensus = summary.getConsensusRecommendation().name();
                        }
                    }
                }

                if (!evidenceList.isEmpty()) {
                    decision.setEvidenceSummary(objectMapper.writeValueAsString(evidenceList));
                }
                if (!scores.isEmpty()) {
                    BigDecimal sum = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
                    decision.setAggregateEvaluationScore(sum.divide(BigDecimal.valueOf(scores.size()), 2, java.math.RoundingMode.HALF_UP));
                }
                if (consensus != null) {
                    decision.setConsensusRecommendation(consensus);
                }
            } catch (Exception e) {
                log.debug("Could not snapshot evaluation evidence: {}", e.getMessage());
            }
        }
    }

    private void recordAction(Long decisionId, HiringDecisionActionType actionType, User actor,
                              Long companyId, String prevStatus, String newStatus, String notes) {
        try {
            HiringDecisionAction action = HiringDecisionAction.builder()
                    .decisionId(decisionId)
                    .actionType(actionType)
                    .actorId(actor.getId())
                    .actorName(actor.getName() != null ? actor.getName() : actor.getEmail())
                    .actorEmail(actor.getEmail())
                    .actorRole(resolveActorRoleName(actor, companyId))
                    .previousStatus(prevStatus)
                    .newStatus(newStatus)
                    .notes(notes)
                    .build();
            hiringDecisionActionRepository.save(action);
        } catch (Exception e) {
            log.warn("Failed to record hiring decision action: {}", e.getMessage());
        }
    }

    private void dispatchSubmissionNotification(HiringDecision decision, JobApplication application,
                                                User user, boolean requiresApproval, Long approverId) {
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService == null) return;

        try {
            if (requiresApproval && approverId != null) {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(approverId)
                        .type(NotificationType.GENERAL)
                        .title("Hiring Decision Approval Required")
                        .message("Decision submitted for application #" + application.getId() + " requiring your sign-off.")
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(application.getId())
                        .build());
            } else if (application.getAssignedRecruiterId() != null) {
                notificationService.createNotification(CreateNotificationCommand.builder()
                        .userId(application.getAssignedRecruiterId())
                        .type(NotificationType.APPLICATION_STATUS_CHANGED)
                        .title("Hiring Decision Submitted")
                        .message("Hiring decision recorded for application #" + application.getId() + ": " + decision.getDecision())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .relatedResourceId(application.getId())
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to dispatch hiring decision notification: {}", e.getMessage());
        }
    }

    private void dispatchApprovalNotification(HiringDecision decision, JobApplication application, User approver, boolean approved) {
        NotificationService notificationService = notificationServiceProvider.getIfAvailable();
        if (notificationService == null || decision.getDecisionMakerId() == null) return;

        try {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(decision.getDecisionMakerId())
                    .type(NotificationType.GENERAL)
                    .title("Hiring Decision " + (approved ? "Approved" : "Rejected/Returned"))
                    .message("Your hiring decision for application #" + application.getId() + " was " +
                            (approved ? "approved by " : "rejected/returned by ") + approver.getEmail())
                    .relatedResourceType(RelatedResourceType.APPLICATION)
                    .relatedResourceId(application.getId())
                    .build());
        } catch (Exception e) {
            log.warn("Failed to dispatch approval notification: {}", e.getMessage());
        }
    }

    private void recordAuditLog(String action, Long companyId, String targetType, Long targetId, User actor, String details) {
        SuperAdminAuditLogRepository auditRepo = auditLogRepositoryProvider.getIfAvailable();
        if (auditRepo != null) {
            try {
                SuperAdminAuditLog audit = SuperAdminAuditLog.builder()
                        .action(action)
                        .category(AuditCategory.APPLICATION_LIFECYCLE.name())
                        .severity(AuditSeverity.INFO)
                        .actorEmail(actor.getEmail())
                        .actorId(actor.getId())
                        .tenantId(companyId)
                        .targetId(targetId)
                        .details(details)
                        .build();
                auditRepo.save(audit);
            } catch (Exception e) {
                log.warn("Failed to persist recruitment audit log: {}", e.getMessage());
            }
        }
    }

    private HiringDecisionType mapStatusToType(HiringDecisionStatus status) {
        if (status == null) return HiringDecisionType.HOLD;
        return switch (status) {
            case APPROVED -> HiringDecisionType.HIRE;
            case REJECTED -> HiringDecisionType.REJECT;
            case ON_HOLD, WITHDRAWN -> HiringDecisionType.HOLD;
            default -> HiringDecisionType.HOLD;
        };
    }

    private HiringDecisionDto mapToDto(HiringDecision d) {
        return HiringDecisionDto.builder()
                .id(d.getId())
                .applicationId(d.getApplicationId())
                .jobId(d.getJobId())
                .companyId(d.getCompanyId())
                .decisionMakerId(d.getDecisionMakerId())
                .decisionMakerName(d.getDecisionMakerName())
                .decision(d.getDecision())
                .workflowStatus(d.getWorkflowStatus())
                .decisionType(d.getDecisionType())
                .recommendation(d.getRecommendation())
                .rationale(d.getRationale())
                .notes(d.getNotes())
                .requiresApproval(d.getRequiresApproval())
                .approvalStatus(d.getApprovalStatus())
                .approverId(d.getApproverId())
                .approverName(d.getApproverName())
                .approvalNotes(d.getApprovalNotes())
                .approvedAt(d.getApprovedAt())
                .isOverride(d.getIsOverride())
                .isOverridden(d.getIsOverride())
                .overrideReason(d.getOverrideReason())
                .originalDecision(d.getOriginalDecision())
                .overrideActorId(d.getOverrideActorId())
                .decidedAt(d.getDecidedAt())
                .submittedAt(d.getSubmittedAt())
                .submittedByUserId(d.getSubmittedByUserId())
                .isSuperseded(d.getIsSuperseded())
                .supersededById(d.getSupersededById())
                .supersededDecisionId(d.getSupersededDecisionId())
                .recommendedSalary(d.getRecommendedSalary())
                .recommendedCurrency(d.getRecommendedCurrency())
                .recommendedTitle(d.getRecommendedTitle())
                .evidenceSummary(d.getEvidenceSummary())
                .aggregateEvaluationScore(d.getAggregateEvaluationScore())
                .consensusRecommendation(d.getConsensusRecommendation())
                .version(d.getVersion())
                .createdAt(d.getCreatedAt())
                .updatedAt(d.getUpdatedAt())
                .build();
    }

    private HiringDecisionActionDto mapActionToDto(HiringDecisionAction a) {
        return HiringDecisionActionDto.builder()
                .id(a.getId())
                .decisionId(a.getDecisionId())
                .actionType(a.getActionType())
                .actorId(a.getActorId())
                .actorName(a.getActorName())
                .actorEmail(a.getActorEmail())
                .actorRole(a.getActorRole())
                .previousStatus(a.getPreviousStatus())
                .newStatus(a.getNewStatus())
                .notes(a.getNotes())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private void emitOutboxEvent(EventType eventType, HiringDecision decision, User actor, Long companyId) {
        TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null
                ? transactionalOutboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null || decision == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("decisionId", decision.getId());
        payload.put("applicationId", decision.getApplicationId());
        payload.put("companyId", companyId);
        payload.put("decisionType", decision.getDecision() != null ? decision.getDecision().name() : null);
        payload.put("decisionStatus", decision.getWorkflowStatus() != null ? decision.getWorkflowStatus().name() : null);
        payload.put("actorUserId", actor != null ? actor.getId() : null);
        payload.put("actorRole", actor != null ? resolveActorRoleName(actor, companyId) : "SYSTEM");
        payload.put("decisionTimestamp", LocalDateTime.now().toString());

        outboxService.recordEvent(
                eventType,
                "HIRING_DECISION",
                decision.getId(),
                actor != null ? actor.getId() : null,
                String.valueOf(companyId),
                UUID.randomUUID().toString(),
                payload
        );
    }

    private void assertDecisionApprovalEntitlement(Long companyId) {
        if (companyId != null && entitlementEvaluationServiceProvider != null && entitlementEvaluationServiceProvider.getIfAvailable() != null) {
            BillingAccountRepository billingRepo = billingAccountRepositoryProvider != null ? billingAccountRepositoryProvider.getIfAvailable() : null;
            if (billingRepo != null) {
                Optional<BillingAccountEntity> accountOpt = billingRepo.findByCompanyId(companyId);
                if (accountOpt.isPresent()) {
                    Long billingAccountId = accountOpt.get().getId();
                    if (!entitlementEvaluationServiceProvider.getIfAvailable().hasCapability(billingAccountId, "interview.decisions.approval_workflows")) {
                        throw new FeatureNotEntitledException("interview.decisions.approval_workflows", billingAccountId,
                                "Company subscription is not entitled to Hiring Decision Approval Workflows [interview.decisions.approval_workflows]");
                    }
                }
            }
        }
    }
}

