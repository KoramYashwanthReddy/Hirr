package com.hyrrapp.modules.recruitment.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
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
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.entity.*;
import com.hyrrapp.modules.recruitment.enums.*;
import com.hyrrapp.modules.recruitment.repository.*;
import com.hyrrapp.modules.recruitment.service.PreHireVerificationAndConfirmationService;
import com.hyrrapp.modules.automation.enums.EventType;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PreHireVerificationAndConfirmationServiceImpl implements PreHireVerificationAndConfirmationService {

    private final PreHireWorkflowRepository preHireWorkflowRepository;
    private final PreHireVerificationCaseRepository verificationCaseRepository;
    private final PreHireRequirementTemplateRepository requirementTemplateRepository;
    private final PreHireEvidenceSubmissionRepository evidenceSubmissionRepository;
    private final FinalHiringConfirmationRepository finalHiringConfirmationRepository;
    private final JobOfferRepository jobOfferRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final ApplicationDocumentRepository applicationDocumentRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;
    private final ObjectProvider<NotificationService> notificationServiceProvider;
    private final ObjectProvider<EmailCommunicationService> emailCommunicationServiceProvider;
    @Autowired(required = false)
    @Setter
    private ObjectProvider<TransactionalOutboxService> transactionalOutboxServiceProvider;

    private User getAuthenticatedUser(String username) {
        return userRepository.findByEmail(username)
                .orElseThrow(() -> new UnauthorizedException("User not authenticated or does not exist: " + username));
    }

    private User getAuthenticatedRecruiter(String username) {
        User user = getAuthenticatedUser(username);
        if (user.getRole() == Role.USER) {
            throw new UnauthorizedException("Access denied: candidate accounts cannot manage pre-hire verification workflows");
        }
        return user;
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

    // ─── 1. CREATE PRE-HIRE WORKFLOW ───

    @Override
    @Transactional
    public PreHireWorkflowDto createPreHireWorkflow(Long companyId, PreHireWorkflowCreateRequest request, String username) {
        User recruiter = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "MANAGE_OFFERS");

        if (request == null || request.getApplicationId() == null) {
            throw new BadRequestException("Application ID is required to initiate pre-hire verification");
        }

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("JobApplication not found with id: " + request.getApplicationId()));

        if (application.getCompanyId() != null && !application.getCompanyId().equals(companyId)) {
            throw new UnauthorizedException("Access denied: application does not belong to specified company");
        }

        if (preHireWorkflowRepository.existsByApplicationId(request.getApplicationId())) {
            throw new DuplicateResourceException("Pre-hire verification workflow already exists for application: " + request.getApplicationId());
        }

        // Verify accepted offer precondition
        JobOffer offer = jobOfferRepository.findFirstByApplicationIdAndIsSupersededFalseOrderByCreatedAtDesc(request.getApplicationId())
                .orElseThrow(() -> new IllegalStateException("Pre-hire verification requires a valid job offer for application: " + request.getApplicationId()));

        if (offer.getStatus() != OfferStatus.ACCEPTED) {
            throw new IllegalStateException("Pre-hire verification requires an ACCEPTED job offer; current offer status is: " + offer.getStatus());
        }

        Long candidateId = application.getUserId() != null ? application.getUserId() :
                (application.getUser() != null ? application.getUser().getId() : offer.getCandidateId());

        // Resolve templates
        List<PreHireRequirementTemplate> templates = resolveRequirementTemplates(companyId, request.getCustomRequirementTemplateIds());

        LocalDate dueDate = request.getTargetStartDate() != null
                ? request.getTargetStartDate().minusDays(3)
                : LocalDate.now().plusDays(7);

        PreHireWorkflow workflow = PreHireWorkflow.builder()
                .companyId(companyId)
                .applicationId(application.getId())
                .candidateId(candidateId)
                .offerId(offer.getId())
                .offerVersion(offer.getVersion() != null ? offer.getVersion().intValue() : 1)
                .status(PreHireWorkflowStatus.INITIATED)
                .readinessStatus(FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION)
                .targetStartDate(request.getTargetStartDate())
                .notes(request.getNotes())
                .totalCases(templates.size())
                .verifiedCases(0)
                .waivedCases(0)
                .failedCases(0)
                .pendingCases(templates.size())
                .build();

        List<PreHireVerificationCase> cases = new ArrayList<>();
        for (PreHireRequirementTemplate template : templates) {
            PreHireVerificationCase vCase = PreHireVerificationCase.builder()
                    .workflow(workflow)
                    .companyId(companyId)
                    .templateId(template.getId())
                    .requirementKey(template.getRequirementKey())
                    .requirementName(template.getRequirementName())
                    .category(template.getCategory())
                    .description(template.getDescription())
                    .isMandatory(Boolean.TRUE.equals(template.getIsMandatory()))
                    .evidenceRequired(Boolean.TRUE.equals(template.getEvidenceRequired()))
                    .status(Boolean.TRUE.equals(template.getEvidenceRequired())
                            ? VerificationCaseStatus.AWAITING_CANDIDATE_INFO
                            : VerificationCaseStatus.NOT_STARTED)
                    .isWaived(false)
                    .dueDate(dueDate)
                    .build();
            cases.add(vCase);
        }
        workflow.setCases(cases);

        PreHireWorkflow saved = preHireWorkflowRepository.save(workflow);
        log.info("Created pre-hire workflow ID {} with {} cases for application ID {}", saved.getId(), cases.size(), application.getId());

        emitOutboxEvent(EventType.PRE_HIRE_VERIFICATION_INITIATED, saved.getId(), saved.getApplicationId(),
                saved.getCompanyId(), saved.getCandidateId(), saved.getStatus().name(), null, recruiter.getId(), saved.getTargetStartDate());

        // Send candidate notification and email
        sendCandidateInitiationNotification(candidateId, saved);

        return mapToWorkflowDto(saved);
    }

    private List<PreHireRequirementTemplate> resolveRequirementTemplates(Long companyId, List<Long> customTemplateIds) {
        if (customTemplateIds != null && !customTemplateIds.isEmpty()) {
            return requirementTemplateRepository.findAllById(customTemplateIds);
        }
        List<PreHireRequirementTemplate> existing = requirementTemplateRepository.findActiveTemplatesForCompany(companyId);
        if (!existing.isEmpty()) {
            return existing;
        }

        // Seed standard enterprise default requirements
        List<PreHireRequirementTemplate> defaults = List.of(
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("ID_GOVT_PHOTO")
                        .requirementName("Government Issued Photo Identification")
                        .category(PreHireRequirementCategory.IDENTITY)
                        .description("Official government photo ID (Passport, National ID, or Driver's License)")
                        .isMandatory(true)
                        .evidenceRequired(true)
                        .displayOrder(1)
                        .build(),
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("DEGREE_VERIFICATION")
                        .requirementName("Highest Educational Degree Certificate")
                        .category(PreHireRequirementCategory.EDUCATION)
                        .description("Degree certificate or official transcript of highest completed degree")
                        .isMandatory(true)
                        .evidenceRequired(true)
                        .displayOrder(2)
                        .build(),
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("PRIOR_EMPLOYMENT_CHECK")
                        .requirementName("Prior Employment Experience Verification")
                        .category(PreHireRequirementCategory.EMPLOYMENT_HISTORY)
                        .description("Relieving letter or experience certificate from most recent employer")
                        .isMandatory(true)
                        .evidenceRequired(true)
                        .displayOrder(3)
                        .build(),
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("WORK_AUTH_VISA")
                        .requirementName("Work Authorization & Right-to-Work Documentation")
                        .category(PreHireRequirementCategory.WORK_AUTHORIZATION)
                        .description("Proof of legal eligibility to work in jurisdiction (citizenship, visa, or permit)")
                        .isMandatory(true)
                        .evidenceRequired(true)
                        .displayOrder(4)
                        .build(),
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("PROFESSIONAL_REFERENCE")
                        .requirementName("Professional References Verification")
                        .category(PreHireRequirementCategory.PROFESSIONAL_REFERENCE)
                        .description("Two supervisory professional reference contacts and verification")
                        .isMandatory(false)
                        .evidenceRequired(false)
                        .displayOrder(5)
                        .build(),
                PreHireRequirementTemplate.builder()
                        .companyId(companyId)
                        .requirementKey("CONFIDENTIALITY_DISCLOSURE")
                        .requirementName("Confidentiality & Non-Disclosure Acknowledgment")
                        .category(PreHireRequirementCategory.EMPLOYER_DISCLOSURE)
                        .description("Signed company confidentiality agreement and code of conduct disclosure")
                        .isMandatory(true)
                        .evidenceRequired(true)
                        .displayOrder(6)
                        .build()
        );
        return requirementTemplateRepository.saveAll(defaults);
    }

    // ─── 2. WORKFLOW RETRIEVAL ───

    @Override
    @Transactional(readOnly = true)
    public PreHireWorkflowDto getWorkflowById(Long companyId, Long workflowId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        PreHireWorkflow workflow = preHireWorkflowRepository.findByIdAndCompanyId(workflowId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireWorkflow not found with id: " + workflowId));

        return mapToWorkflowDto(workflow);
    }

    @Override
    @Transactional(readOnly = true)
    public PreHireWorkflowDto getWorkflowByApplicationId(Long companyId, Long applicationId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");

        PreHireWorkflow workflow = preHireWorkflowRepository.findByApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireWorkflow not found for application: " + applicationId));

        if (!workflow.getCompanyId().equals(companyId)) {
            throw new UnauthorizedException("Access denied: workflow does not belong to specified company");
        }

        return mapToWorkflowDto(workflow);
    }

    @Override
    @Transactional(readOnly = true)
    public PreHireWorkflowDto getCandidateWorkflow(String candidateEmail) {
        User candidate = getAuthenticatedUser(candidateEmail);
        List<PreHireWorkflow> workflows = preHireWorkflowRepository.findByCandidateIdOrderByCreatedAtDesc(candidate.getId());
        if (workflows.isEmpty()) {
            throw new ResourceNotFoundException("No active pre-hire onboarding workflow found for candidate: " + candidateEmail);
        }
        return mapToWorkflowDto(workflows.get(0));
    }

    // ─── 3. EVIDENCE SUBMISSION (CANDIDATE) ───

    @Override
    @Transactional
    public PreHireEvidenceSubmissionDto submitEvidence(Long caseId, PreHireEvidenceSubmissionRequest request, String candidateEmail) {
        User candidate = getAuthenticatedUser(candidateEmail);

        PreHireVerificationCase vCase = verificationCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireVerificationCase not found with id: " + caseId));

        PreHireWorkflow workflow = vCase.getWorkflow();
        if (!candidate.getId().equals(workflow.getCandidateId())) {
            throw new UnauthorizedException("Access denied: verification case does not belong to authenticated candidate");
        }

        if (vCase.getStatus() == VerificationCaseStatus.VERIFIED || vCase.getStatus() == VerificationCaseStatus.WAIVED) {
            throw new IllegalStateException("Verification case is already finalized as " + vCase.getStatus() + "; further evidence cannot be submitted.");
        }
        if (vCase.getStatus() == VerificationCaseStatus.CANCELLED) {
            throw new IllegalStateException("Verification case has been cancelled.");
        }

        // Validate document if documentId provided
        String docName = request != null ? request.getDocumentName() : null;
        String docType = request != null ? request.getDocumentType() : null;
        if (request != null && request.getDocumentId() != null) {
            ApplicationDocument doc = applicationDocumentRepository.findById(request.getDocumentId())
                    .orElseThrow(() -> new ResourceNotFoundException("ApplicationDocument not found with id: " + request.getDocumentId()));
            if (!candidate.getId().equals(doc.getCandidateId())) {
                throw new UnauthorizedException("Access denied: document does not belong to authenticated candidate");
            }
            if (docName == null) {
                docName = doc.getOriginalFilename();
            }
            if (docType == null) {
                docType = doc.getDocumentCategory() != null ? doc.getDocumentCategory().name() : "DOCUMENT";
            }
        }

        PreHireEvidenceSubmission submission = PreHireEvidenceSubmission.builder()
                .verificationCase(vCase)
                .companyId(workflow.getCompanyId())
                .candidateId(candidate.getId())
                .documentId(request != null ? request.getDocumentId() : null)
                .documentName(docName != null ? docName : "Evidence_Document")
                .documentType(docType != null ? docType : "PDF")
                .submissionNotes(request != null ? request.getCandidateNotes() : null)
                .submittedAt(LocalDateTime.now())
                .status("SUBMITTED")
                .build();

        PreHireEvidenceSubmission savedSubmission = evidenceSubmissionRepository.save(submission);

        emitOutboxEvent(EventType.PRE_HIRE_EVIDENCE_SUBMITTED, workflow.getId(), workflow.getApplicationId(),
                workflow.getCompanyId(), candidate.getId(), workflow.getStatus().name(), vCase.getId(), candidate.getId(), workflow.getTargetStartDate());

        // Advance case status to SUBMITTED
        vCase.setStatus(VerificationCaseStatus.SUBMITTED);
        vCase.setCandidateNotes(request != null ? request.getCandidateNotes() : null);
        verificationCaseRepository.save(vCase);

        // Recalculate workflow stats and readiness
        recomputeWorkflowMetrics(workflow);

        log.info("Candidate ID {} submitted evidence for verification case ID {}", candidate.getId(), vCase.getId());
        return mapToSubmissionDto(savedSubmission);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PreHireEvidenceSubmissionDto> getCaseEvidenceSubmissions(Long caseId, String candidateEmail) {
        User user = getAuthenticatedUser(candidateEmail);

        PreHireVerificationCase vCase = verificationCaseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireVerificationCase not found with id: " + caseId));

        PreHireWorkflow workflow = vCase.getWorkflow();
        boolean isCandidate = user.getId().equals(workflow.getCandidateId());
        boolean isRecruiter = user.getRole() != Role.USER;

        if (!isCandidate && !isRecruiter) {
            throw new UnauthorizedException("Access denied: you do not have permission to inspect evidence for this case");
        }

        return evidenceSubmissionRepository.findByVerificationCaseIdOrderBySubmittedAtDesc(caseId).stream()
                .map(this::mapToSubmissionDto)
                .collect(Collectors.toList());
    }

    // ─── 4. REVIEW VERIFICATION CASE (RECRUITER) ───

    @Override
    @Transactional
    public PreHireVerificationCaseDto reviewVerificationCase(Long companyId, Long caseId, VerificationCaseReviewRequest request, String username) {
        User reviewer = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "MANAGE_OFFERS");

        if (request == null || request.getStatus() == null) {
            throw new BadRequestException("Review status is required (VERIFIED, FAILED, or ADDITIONAL_INFO_REQUIRED)");
        }

        PreHireVerificationCase vCase = verificationCaseRepository.findByIdAndCompanyId(caseId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireVerificationCase not found with id: " + caseId));

        if (Boolean.TRUE.equals(vCase.getIsWaived())) {
            throw new IllegalStateException("Verification case has already been waived; cannot be reviewed without revoking waiver.");
        }

        VerificationCaseStatus targetStatus = request.getStatus();
        if (targetStatus != VerificationCaseStatus.VERIFIED &&
            targetStatus != VerificationCaseStatus.FAILED &&
            targetStatus != VerificationCaseStatus.ADDITIONAL_INFO_REQUIRED) {
            throw new BadRequestException("Invalid review outcome: " + targetStatus + ". Must be VERIFIED, FAILED, or ADDITIONAL_INFO_REQUIRED.");
        }

        if (targetStatus == VerificationCaseStatus.FAILED && (request.getFailureReason() == null || request.getFailureReason().isBlank())) {
            throw new BadRequestException("Failure reason is mandatory when recording a FAILED verification outcome");
        }

        vCase.setStatus(targetStatus);
        vCase.setReviewerUserId(reviewer.getId());
        vCase.setReviewerName(reviewer.getName());
        vCase.setReviewedAt(LocalDateTime.now());
        vCase.setReviewNotes(request.getReviewNotes());
        if (targetStatus == VerificationCaseStatus.FAILED) {
            vCase.setFailureReason(request.getFailureReason());
        }

        PreHireVerificationCase saved = verificationCaseRepository.save(vCase);
        recomputeWorkflowMetrics(vCase.getWorkflow());

        // Notify candidate if additional info requested or failed
        if (targetStatus == VerificationCaseStatus.ADDITIONAL_INFO_REQUIRED) {
            sendAdditionalInfoRequiredNotification(vCase.getWorkflow().getCandidateId(), saved);
        } else if (targetStatus == VerificationCaseStatus.FAILED) {
            sendCaseFailedNotification(vCase.getWorkflow().getCandidateId(), saved);
        } else if (targetStatus == VerificationCaseStatus.VERIFIED) {
            sendCaseVerifiedNotification(vCase.getWorkflow().getCandidateId(), saved);
        }

        log.info("Recruiter ID {} reviewed verification case ID {} with outcome {}", reviewer.getId(), caseId, targetStatus);
        return mapToCaseDto(saved);
    }

    // ─── 5. WAIVE VERIFICATION CASE (RECRUITER) ───

    @Override
    @Transactional
    public PreHireVerificationCaseDto waiveVerificationCase(Long companyId, Long caseId, VerificationCaseWaiverRequest request, String username) {
        User actor = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "MANAGE_OFFERS");

        if (request == null || request.getWaiverReason() == null || request.getWaiverReason().isBlank()) {
            throw new BadRequestException("Explicit waiver reason is required to waive a verification prerequisite");
        }

        PreHireVerificationCase vCase = verificationCaseRepository.findByIdAndCompanyId(caseId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireVerificationCase not found with id: " + caseId));

        vCase.setIsWaived(true);
        vCase.setStatus(VerificationCaseStatus.WAIVED);
        vCase.setWaiverReason(request.getWaiverReason().trim());
        vCase.setWaivedByUserId(actor.getId());
        vCase.setWaivedByName(actor.getName());
        vCase.setWaivedAt(LocalDateTime.now());

        PreHireVerificationCase saved = verificationCaseRepository.save(vCase);
        recomputeWorkflowMetrics(vCase.getWorkflow());

        log.info("Recruiter ID {} waived verification case ID {} with reason: {}", actor.getId(), caseId, request.getWaiverReason());
        return mapToCaseDto(saved);
    }

    // ─── 6. EVALUATE READINESS ───

    @Override
    @Transactional
    public PreHireReadinessEvaluationDto evaluateReadiness(Long companyId, Long workflowId, String username) {
        getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "VIEW_APPLICATIONS");
        return calculateAndPersistReadiness(companyId, workflowId);
    }

    private PreHireReadinessEvaluationDto calculateAndPersistReadiness(Long companyId, Long workflowId) {
        PreHireWorkflow workflow = preHireWorkflowRepository.findByIdAndCompanyId(workflowId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireWorkflow not found with id: " + workflowId));

        List<PreHireVerificationCase> cases = verificationCaseRepository.findByWorkflowId(workflowId);

        int totalCases = cases.size();
        int mandatoryCases = 0;
        int verifiedMandatoryCases = 0;
        int waivedMandatoryCases = 0;
        int failedCases = 0;
        int pendingCases = 0;

        List<String> blockers = new ArrayList<>();
        List<String> pendingRequirements = new ArrayList<>();

        boolean anyMandatoryFailed = false;
        boolean anyMandatoryAddInfo = false;
        boolean anyMandatoryAwaitingSubmission = false;
        boolean anyMandatoryUnderReview = false;

        for (PreHireVerificationCase c : cases) {
            boolean isMandatory = Boolean.TRUE.equals(c.getIsMandatory());
            if (isMandatory) {
                mandatoryCases++;
            }

            if (c.getStatus() == VerificationCaseStatus.VERIFIED) {
                if (isMandatory) verifiedMandatoryCases++;
            } else if (c.getStatus() == VerificationCaseStatus.WAIVED || Boolean.TRUE.equals(c.getIsWaived())) {
                if (isMandatory) waivedMandatoryCases++;
            } else if (c.getStatus() == VerificationCaseStatus.FAILED) {
                failedCases++;
                if (isMandatory) {
                    anyMandatoryFailed = true;
                    blockers.add("Mandatory requirement '" + c.getRequirementName() + "' has FAILED verification: " + c.getFailureReason());
                }
            } else {
                pendingCases++;
                pendingRequirements.add(c.getRequirementName() + " (" + c.getStatus() + ")");
                if (isMandatory) {
                    if (c.getStatus() == VerificationCaseStatus.ADDITIONAL_INFO_REQUIRED) {
                        anyMandatoryAddInfo = true;
                        blockers.add("Mandatory requirement '" + c.getRequirementName() + "' requires additional information from candidate.");
                    } else if (c.getStatus() == VerificationCaseStatus.AWAITING_CANDIDATE_INFO || c.getStatus() == VerificationCaseStatus.NOT_STARTED) {
                        anyMandatoryAwaitingSubmission = true;
                        blockers.add("Mandatory requirement '" + c.getRequirementName() + "' is awaiting candidate evidence submission.");
                    } else if (c.getStatus() == VerificationCaseStatus.SUBMITTED || c.getStatus() == VerificationCaseStatus.UNDER_REVIEW) {
                        anyMandatoryUnderReview = true;
                        blockers.add("Mandatory requirement '" + c.getRequirementName() + "' has been submitted and is awaiting reviewer outcome.");
                    }
                }
            }
        }

        FinalHiringReadinessStatus calculatedReadiness;
        boolean isReady = false;

        if (anyMandatoryFailed) {
            calculatedReadiness = FinalHiringReadinessStatus.MANDATORY_CHECKS_FAILED;
        } else if (anyMandatoryAddInfo) {
            calculatedReadiness = FinalHiringReadinessStatus.ADDITIONAL_INFO_REQUESTED;
        } else if (anyMandatoryAwaitingSubmission) {
            calculatedReadiness = FinalHiringReadinessStatus.AWAITING_CANDIDATE_SUBMISSION;
        } else if (anyMandatoryUnderReview) {
            calculatedReadiness = FinalHiringReadinessStatus.AWAITING_REVIEWER_ACTION;
        } else if (verifiedMandatoryCases + waivedMandatoryCases == mandatoryCases) {
            calculatedReadiness = FinalHiringReadinessStatus.READY_FOR_FINAL_CONFIRMATION;
            isReady = true;
        } else {
            calculatedReadiness = FinalHiringReadinessStatus.BLOCKED;
        }

        workflow.setTotalCases(totalCases);
        workflow.setVerifiedCases(verifiedMandatoryCases);
        workflow.setWaivedCases(waivedMandatoryCases);
        workflow.setFailedCases(failedCases);
        workflow.setPendingCases(pendingCases);
        workflow.setReadinessStatus(calculatedReadiness);
        if (isReady && workflow.getStatus() == PreHireWorkflowStatus.INITIATED) {
            workflow.setStatus(PreHireWorkflowStatus.READY_FOR_CONFIRMATION);
        } else if (!isReady && workflow.getStatus() == PreHireWorkflowStatus.INITIATED && pendingCases < totalCases) {
            workflow.setStatus(PreHireWorkflowStatus.IN_PROGRESS);
        }
        preHireWorkflowRepository.save(workflow);

        if (isReady) {
            emitOutboxEvent(EventType.PRE_HIRE_VERIFICATION_COMPLETED, workflow.getId(), workflow.getApplicationId(),
                    workflow.getCompanyId(), workflow.getCandidateId(), workflow.getStatus().name(), null, null, workflow.getTargetStartDate());
        }

        return PreHireReadinessEvaluationDto.builder()
                .workflowId(workflow.getId())
                .applicationId(workflow.getApplicationId())
                .candidateId(workflow.getCandidateId())
                .companyId(workflow.getCompanyId())
                .readinessStatus(calculatedReadiness)
                .isReadyForFinalConfirmation(isReady)
                .totalCases(totalCases)
                .mandatoryCases(mandatoryCases)
                .verifiedMandatoryCases(verifiedMandatoryCases)
                .waivedMandatoryCases(waivedMandatoryCases)
                .failedCases(failedCases)
                .pendingCases(pendingCases)
                .blockers(blockers)
                .pendingRequirements(pendingRequirements)
                .evaluationTimestamp(LocalDateTime.now())
                .build();
    }

    private void recomputeWorkflowMetrics(PreHireWorkflow workflow) {
        calculateAndPersistReadiness(workflow.getCompanyId(), workflow.getId());
    }

    // ─── 7. FINAL HIRING CONFIRMATION ───

    @Override
    @Transactional
    public FinalHiringConfirmationDto confirmFinalHiring(Long companyId, Long workflowId, FinalHiringConfirmationRequest request, String username) {
        User recruiter = getAuthenticatedRecruiter(username);
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "MANAGE_OFFERS");

        PreHireWorkflow workflow = preHireWorkflowRepository.findByIdAndCompanyId(workflowId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("PreHireWorkflow not found with id: " + workflowId));

        // Idempotency: idempotencyKey check
        String idempotencyKey = request != null ? request.getIdempotencyKey() : null;
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            Optional<FinalHiringConfirmation> existing = finalHiringConfirmationRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Idempotent replay detected for idempotencyKey: {}", idempotencyKey);
                return mapToConfirmationDto(existing.get());
            }
        }

        // Idempotency: existing confirmation for workflow
        Optional<FinalHiringConfirmation> existingByWorkflow = finalHiringConfirmationRepository.findByWorkflowId(workflowId);
        if (existingByWorkflow.isPresent()) {
            log.info("Pre-hire workflow ID {} is already confirmed; returning existing confirmation", workflowId);
            return mapToConfirmationDto(existingByWorkflow.get());
        }

        // Authoritative server-side readiness validation
        PreHireReadinessEvaluationDto readiness = evaluateReadiness(companyId, workflowId, username);
        if (!Boolean.TRUE.equals(readiness.getIsReadyForFinalConfirmation())) {
            throw new IllegalStateException("Cannot confirm final hiring: mandatory pre-hire verification prerequisites are incomplete. Blockers: "
                    + String.join("; ", readiness.getBlockers()));
        }

        // Verify accepted offer precondition
        JobOffer offer = jobOfferRepository.findById(workflow.getOfferId())
                .orElseThrow(() -> new ResourceNotFoundException("JobOffer not found with id: " + workflow.getOfferId()));

        if (offer.getStatus() != OfferStatus.ACCEPTED) {
            throw new IllegalStateException("Final hiring confirmation requires an ACCEPTED job offer. Current status: " + offer.getStatus());
        }

        // Canonical Module 14 status transition to HIRED
        applicationLifecycleEngine.executeTransition(
                ApplicationTransitionCommand.builder()
                        .applicationId(workflow.getApplicationId())
                        .targetStatus(ApplicationStatus.HIRED)
                        .reason("Pre-hire verification prerequisites satisfied. Final hiring confirmed.")
                        .notes("Workflow ID: " + workflow.getId() + ", Offer ID: " + workflow.getOfferId() + ", Version: " + workflow.getOfferVersion())
                        .actorEmail(recruiter.getEmail())
                        .actorRole(resolveActorRoleName(recruiter, companyId))
                        .build()
        );

        // Record durable FinalHiringConfirmation
        FinalHiringConfirmation confirmation = FinalHiringConfirmation.builder()
                .workflowId(workflow.getId())
                .applicationId(workflow.getApplicationId())
                .candidateId(workflow.getCandidateId())
                .companyId(companyId)
                .offerId(workflow.getOfferId())
                .offerVersion(workflow.getOfferVersion())
                .confirmedByUserId(recruiter.getId())
                .confirmedByName(recruiter.getName())
                .confirmedAt(LocalDateTime.now())
                .confirmationNotes(request != null ? request.getConfirmationNotes() : null)
                .idempotencyKey(idempotencyKey)
                .downstreamHandoffStatus("COMPLETED")
                .build();

        FinalHiringConfirmation savedConfirmation = finalHiringConfirmationRepository.save(confirmation);

        // Advance workflow state to CONFIRMED
        workflow.setStatus(PreHireWorkflowStatus.CONFIRMED);
        workflow.setCompletedAt(LocalDateTime.now());
        workflow.setConfirmedAt(LocalDateTime.now());
        workflow.setConfirmedByUserId(recruiter.getId());
        preHireWorkflowRepository.save(workflow);

        emitOutboxEvent(EventType.FINAL_HIRING_CONFIRMED, workflow.getId(), workflow.getApplicationId(),
                workflow.getCompanyId(), workflow.getCandidateId(), workflow.getStatus().name(), null, recruiter.getId(), workflow.getTargetStartDate());

        // Send notifications and email to candidate
        sendFinalHiringConfirmationNotification(workflow.getCandidateId(), savedConfirmation);

        log.info("Final hiring successfully confirmed for workflow ID {}, application ID {}, candidate ID {}",
                workflow.getId(), workflow.getApplicationId(), workflow.getCandidateId());

        return mapToConfirmationDto(savedConfirmation);
    }

    // ─── NOTIFICATION & EMAIL HELPERS ───

    private void sendCandidateInitiationNotification(Long candidateId, PreHireWorkflow workflow) {
        NotificationService notif = notificationServiceProvider.getIfAvailable();
        if (notif != null) {
            try {
                notif.createNotification(CreateNotificationCommand.builder()
                        .userId(candidateId)
                        .type(NotificationType.PRE_HIRE_VERIFICATION_INITIATED)
                        .title("Pre-Hire Onboarding Verification Initiated")
                        .message("Welcome! Your pre-hire onboarding verification workflow has been created. Please review and submit the required verification documentation.")
                        .relatedResourceId(workflow.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to deliver pre-hire initiation notification: {}", ex.getMessage());
            }
        }

        EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
        if (emailService != null) {
            userRepository.findById(candidateId).ifPresent(user -> {
                try {
                    emailService.sendEmail(SendEmailRequest.builder()
                            .recipientEmail(user.getEmail())
                            .emailType(EmailType.PRE_HIRE_VERIFICATION_INITIATED)
                            .templateVariables(Map.of(
                                    "candidateName", user.getName() != null ? user.getName() : "Candidate",
                                    "workflowId", workflow.getId(),
                                    "totalCases", workflow.getTotalCases(),
                                    "targetStartDate", workflow.getTargetStartDate() != null ? workflow.getTargetStartDate().toString() : "TBD"
                            ))
                            .build());
                } catch (Exception ex) {
                    log.warn("Failed to deliver pre-hire initiation email: {}", ex.getMessage());
                }
            });
        }
    }

    private void sendAdditionalInfoRequiredNotification(Long candidateId, PreHireVerificationCase vCase) {
        NotificationService notif = notificationServiceProvider.getIfAvailable();
        if (notif != null) {
            try {
                notif.createNotification(CreateNotificationCommand.builder()
                        .userId(candidateId)
                        .type(NotificationType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED)
                        .title("Additional Verification Evidence Needed")
                        .message("Your reviewer has requested additional information for: " + vCase.getRequirementName() + ". Notes: " + vCase.getReviewNotes())
                        .relatedResourceId(vCase.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to deliver additional info notification: {}", ex.getMessage());
            }
        }

        EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
        if (emailService != null) {
            userRepository.findById(candidateId).ifPresent(user -> {
                try {
                    emailService.sendEmail(SendEmailRequest.builder()
                            .recipientEmail(user.getEmail())
                            .emailType(EmailType.PRE_HIRE_ADDITIONAL_INFO_REQUIRED)
                            .templateVariables(Map.of(
                                    "candidateName", user.getName() != null ? user.getName() : "Candidate",
                                    "requirementName", vCase.getRequirementName(),
                                    "reviewNotes", vCase.getReviewNotes() != null ? vCase.getReviewNotes() : "Please upload updated verification documentation."
                            ))
                            .build());
                } catch (Exception ex) {
                    log.warn("Failed to deliver additional info email: {}", ex.getMessage());
                }
            });
        }
    }

    private void sendCaseVerifiedNotification(Long candidateId, PreHireVerificationCase vCase) {
        NotificationService notif = notificationServiceProvider.getIfAvailable();
        if (notif != null) {
            try {
                notif.createNotification(CreateNotificationCommand.builder()
                        .userId(candidateId)
                        .type(NotificationType.PRE_HIRE_CASE_VERIFIED)
                        .title("Verification Prerequisite Verified")
                        .message("Your verification requirement '" + vCase.getRequirementName() + "' has been successfully verified.")
                        .relatedResourceId(vCase.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to deliver case verified notification: {}", ex.getMessage());
            }
        }
    }

    private void sendCaseFailedNotification(Long candidateId, PreHireVerificationCase vCase) {
        NotificationService notif = notificationServiceProvider.getIfAvailable();
        if (notif != null) {
            try {
                notif.createNotification(CreateNotificationCommand.builder()
                        .userId(candidateId)
                        .type(NotificationType.PRE_HIRE_CASE_FAILED)
                        .title("Verification Prerequisite Failed")
                        .message("Verification requirement '" + vCase.getRequirementName() + "' did not pass verification: " + vCase.getFailureReason())
                        .relatedResourceId(vCase.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to deliver case failed notification: {}", ex.getMessage());
            }
        }
    }

    private void sendFinalHiringConfirmationNotification(Long candidateId, FinalHiringConfirmation confirmation) {
        NotificationService notif = notificationServiceProvider.getIfAvailable();
        if (notif != null) {
            try {
                notif.createNotification(CreateNotificationCommand.builder()
                        .userId(candidateId)
                        .type(NotificationType.FINAL_HIRING_CONFIRMED)
                        .title("Welcome to the Team! Final Hiring Confirmed")
                        .message("Congratulations! All pre-hire onboarding verification prerequisites have been completed and your hiring is officially confirmed.")
                        .relatedResourceId(confirmation.getId())
                        .relatedResourceType(RelatedResourceType.APPLICATION)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to deliver final hiring notification: {}", ex.getMessage());
            }
        }

        EmailCommunicationService emailService = emailCommunicationServiceProvider.getIfAvailable();
        if (emailService != null) {
            userRepository.findById(candidateId).ifPresent(user -> {
                try {
                    emailService.sendEmail(SendEmailRequest.builder()
                            .recipientEmail(user.getEmail())
                            .emailType(EmailType.FINAL_HIRING_CONFIRMED)
                            .templateVariables(Map.of(
                                    "candidateName", user.getName() != null ? user.getName() : "Candidate",
                                    "confirmedByName", confirmation.getConfirmedByName() != null ? confirmation.getConfirmedByName() : "Hiring Team",
                                    "confirmationNotes", confirmation.getConfirmationNotes() != null ? confirmation.getConfirmationNotes() : "All onboarding requirements fulfilled."
                            ))
                            .build());
                } catch (Exception ex) {
                    log.warn("Failed to deliver final hiring email: {}", ex.getMessage());
                }
            });
        }
    }

    // ─── MAPPERS ───

    private PreHireWorkflowDto mapToWorkflowDto(PreHireWorkflow workflow) {
        List<PreHireVerificationCaseDto> caseDtos = workflow.getCases() != null
                ? workflow.getCases().stream().map(this::mapToCaseDto).collect(Collectors.toList())
                : verificationCaseRepository.findByWorkflowId(workflow.getId()).stream().map(this::mapToCaseDto).collect(Collectors.toList());

        return PreHireWorkflowDto.builder()
                .id(workflow.getId())
                .companyId(workflow.getCompanyId())
                .applicationId(workflow.getApplicationId())
                .candidateId(workflow.getCandidateId())
                .offerId(workflow.getOfferId())
                .offerVersion(workflow.getOfferVersion())
                .status(workflow.getStatus())
                .readinessStatus(workflow.getReadinessStatus())
                .totalCases(workflow.getTotalCases())
                .verifiedCases(workflow.getVerifiedCases())
                .waivedCases(workflow.getWaivedCases())
                .failedCases(workflow.getFailedCases())
                .pendingCases(workflow.getPendingCases())
                .targetStartDate(workflow.getTargetStartDate())
                .notes(workflow.getNotes())
                .completedAt(workflow.getCompletedAt())
                .confirmedAt(workflow.getConfirmedAt())
                .confirmedByUserId(workflow.getConfirmedByUserId())
                .createdAt(workflow.getCreatedAt())
                .updatedAt(workflow.getUpdatedAt())
                .cases(caseDtos)
                .build();
    }

    private PreHireVerificationCaseDto mapToCaseDto(PreHireVerificationCase vCase) {
        List<PreHireEvidenceSubmissionDto> submissionDtos = evidenceSubmissionRepository.findByVerificationCaseIdOrderBySubmittedAtDesc(vCase.getId()).stream()
                .map(this::mapToSubmissionDto)
                .collect(Collectors.toList());

        return PreHireVerificationCaseDto.builder()
                .id(vCase.getId())
                .workflowId(vCase.getWorkflow() != null ? vCase.getWorkflow().getId() : null)
                .companyId(vCase.getCompanyId())
                .templateId(vCase.getTemplateId())
                .requirementKey(vCase.getRequirementKey())
                .requirementName(vCase.getRequirementName())
                .category(vCase.getCategory())
                .description(vCase.getDescription())
                .isMandatory(vCase.getIsMandatory())
                .evidenceRequired(vCase.getEvidenceRequired())
                .status(vCase.getStatus())
                .reviewerUserId(vCase.getReviewerUserId())
                .reviewerName(vCase.getReviewerName())
                .reviewedAt(vCase.getReviewedAt())
                .reviewNotes(vCase.getReviewNotes())
                .failureReason(vCase.getFailureReason())
                .isWaived(vCase.getIsWaived())
                .waiverReason(vCase.getWaiverReason())
                .waivedByUserId(vCase.getWaivedByUserId())
                .waivedByName(vCase.getWaivedByName())
                .waivedAt(vCase.getWaivedAt())
                .candidateNotes(vCase.getCandidateNotes())
                .dueDate(vCase.getDueDate())
                .createdAt(vCase.getCreatedAt())
                .updatedAt(vCase.getUpdatedAt())
                .submissions(submissionDtos)
                .build();
    }

    private PreHireEvidenceSubmissionDto mapToSubmissionDto(PreHireEvidenceSubmission submission) {
        return PreHireEvidenceSubmissionDto.builder()
                .id(submission.getId())
                .caseId(submission.getVerificationCase() != null ? submission.getVerificationCase().getId() : null)
                .candidateId(submission.getCandidateId())
                .companyId(submission.getCompanyId())
                .documentId(submission.getDocumentId())
                .documentName(submission.getDocumentName())
                .documentType(submission.getDocumentType())
                .submissionNotes(submission.getSubmissionNotes())
                .submittedAt(submission.getSubmittedAt())
                .status(submission.getStatus())
                .build();
    }

    private FinalHiringConfirmationDto mapToConfirmationDto(FinalHiringConfirmation conf) {
        return FinalHiringConfirmationDto.builder()
                .id(conf.getId())
                .workflowId(conf.getWorkflowId())
                .applicationId(conf.getApplicationId())
                .candidateId(conf.getCandidateId())
                .companyId(conf.getCompanyId())
                .offerId(conf.getOfferId())
                .offerVersion(conf.getOfferVersion())
                .confirmedByUserId(conf.getConfirmedByUserId())
                .confirmedByName(conf.getConfirmedByName())
                .confirmedAt(conf.getConfirmedAt())
                .confirmationNotes(conf.getConfirmationNotes())
                .idempotencyKey(conf.getIdempotencyKey())
                .downstreamHandoffStatus(conf.getDownstreamHandoffStatus())
                .createdAt(conf.getCreatedAt())
                .build();
    }

    private void emitOutboxEvent(EventType eventType, Long workflowId, Long applicationId, Long companyId,
                                Long candidateUserId, String status, Long caseId, Long actorUserId,
                                LocalDate targetStartDate) {
        TransactionalOutboxService outboxService = transactionalOutboxServiceProvider != null
                ? transactionalOutboxServiceProvider.getIfAvailable() : null;
        if (outboxService == null || workflowId == null) {
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("workflowId", workflowId);
        payload.put("applicationId", applicationId);
        payload.put("companyId", companyId);
        payload.put("candidateUserId", candidateUserId);
        payload.put("workflowStatus", status);
        payload.put("caseId", caseId);
        payload.put("actorUserId", actorUserId);
        payload.put("targetStartDate", targetStartDate != null ? targetStartDate.toString() : null);
        payload.put("occurredAt", LocalDateTime.now().toString());

        outboxService.recordEvent(
                eventType,
                "PRE_HIRE_WORKFLOW",
                workflowId,
                actorUserId,
                String.valueOf(companyId),
                UUID.randomUUID().toString(),
                payload
        );
    }
}

