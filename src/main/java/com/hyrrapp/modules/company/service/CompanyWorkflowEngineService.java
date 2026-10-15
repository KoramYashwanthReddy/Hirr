package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyWorkflowEngineService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final VerificationReviewRepository reviewRepository;
    private final CompanyRepository companyRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final VerificationChangeRequestRepository changeRequestRepository;
    private final VerificationWorkflowVersionRepository workflowVersionRepository;
    private final NotificationService notificationService;
    private final EmailCommunicationService emailService;
    private final VerificationWorkflowConfigService workflowConfigService;
    private final WorkflowApplicabilityEvaluator applicabilityEvaluator;
    private final ObjectMapper objectMapper;
    private final CompanyVerificationNotificationService verificationNotificationService;

    @Transactional
    public List<VerificationStage> initializeDefaultStages(CompanyVerificationCase verificationCase) {
        VerificationWorkflowVersion workflowVersion = workflowConfigService.getActiveWorkflowVersionEntity();
        verificationCase.setWorkflowVersionId(workflowVersion.getId());
        verificationCase.setCurrentStage(mapStageType(workflowVersion.getStages().stream()
                .min(Comparator.comparing(VerificationWorkflowStageDefinition::getDisplayOrder))
                .map(VerificationWorkflowStageDefinition::getStageKey)
                .orElseThrow(() -> new BadRequestException("The active verification workflow has no stages"))));
        caseRepository.save(verificationCase);

        List<VerificationStage> stages = new ArrayList<>();

        List<VerificationWorkflowStageDefinition> definitions = workflowVersion.getStages().stream()
                .sorted(Comparator.comparing(VerificationWorkflowStageDefinition::getDisplayOrder))
                .toList();
        for (int i = 0; i < definitions.size(); i++) {
            VerificationWorkflowStageDefinition definition = definitions.get(i);
            WorkflowApplicabilityEvaluator.Evaluation evaluation = applicabilityEvaluator.evaluate(
                    definition.getApplicabilityRule(), verificationCase.getCompany().getCountry(),
                    verificationCase.getCompany().getTaxIdEin(), null);
            stages.add(VerificationStage.builder()
                    .verificationCase(verificationCase)
                    .stageType(mapStageType(definition.getStageKey()))
                    .stageKey(definition.getStageKey())
                    .stageName(definition.getStageName())
                    .sequence(definition.getDisplayOrder() != null ? definition.getDisplayOrder() : i + 1)
                    .status(!evaluation.applicable() ? VerificationStageStatus.NOT_APPLICABLE
                            : (i == 0 ? VerificationStageStatus.NOT_STARTED : VerificationStageStatus.LOCKED))
                    .isMandatory(definition.isMandatory())
                    .isApplicable(evaluation.applicable())
                    .applicabilityReason(evaluation.reason())
                    .build());
        }

        return stageRepository.saveAll(stages);
    }

    private VerificationStageType mapStageType(String stageKey) {
        if (stageKey == null || stageKey.isBlank()) {
            throw new BadRequestException("Verification stage key cannot be null or blank");
        }
        try {
            return VerificationStageType.valueOf(stageKey.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unsupported verification stage key: '" + stageKey + "'. Custom stages without supported stage identities are not permitted.");
        }
    }

    private VerificationStage createStage(CompanyVerificationCase vCase, VerificationStageType type, int seq, VerificationStageStatus status) {
        return VerificationStage.builder()
                .verificationCase(vCase)
                .stageType(type)
                .sequence(seq)
                .status(status)
                .submittedAt(status == VerificationStageStatus.APPROVED || status == VerificationStageStatus.UNDER_REVIEW ? LocalDateTime.now() : null)
                .build();
    }

    @Transactional
    public CompanyVerificationCase approveStage(Long caseId, VerificationStageType stageType, User reviewer, String notes) {
        CompanyVerificationCase vCase = getCaseOrThrow(caseId);

        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseId, stageType)
                .orElseThrow(() -> new ResourceNotFoundException("Stage " + stageType + " not found for case " + caseId));

        ensureStageApplicable(stage);

        if (stage.getStatus() == VerificationStageStatus.APPROVED) {
            log.info("Stage {} is already approved for case {}", stageType, caseId);
            return vCase;
        }

        stage.setStatus(VerificationStageStatus.APPROVED);
        stage.setReviewedAt(LocalDateTime.now());
        stage.setReviewedBy(reviewer);
        stage.setReviewNotes(notes);
        stageRepository.save(stage);

        logReviewAction(vCase, reviewer, "STAGE_APPROVED", stageType, notes, null);
        logAuditEvent(vCase, reviewer.getEmail(), "STAGE_APPROVED", stageType.name(), "Approved stage: " + stageType + ". Notes: " + (notes != null ? notes : "None"));

        // Check next stage progression
        evaluateWorkflowProgress(vCase, reviewer);

        return caseRepository.findById(caseId).orElse(vCase);
    }

    @Transactional
    public CompanyVerificationCase requestChanges(Long caseId, VerificationStageType targetStage, User reviewer, String reason, String notes) {
        CompanyVerificationCase vCase = getCaseOrThrow(caseId);

        VerificationStage stage = stageRepository.findByVerificationCaseIdAndStageType(caseId, targetStage)
                .orElseThrow(() -> new ResourceNotFoundException("Stage " + targetStage + " not found for case " + caseId));

        ensureStageApplicable(stage);

        stage.setStatus(VerificationStageStatus.CHANGES_REQUESTED);
        stage.setReviewedAt(LocalDateTime.now());
        stage.setReviewedBy(reviewer);
        stage.setReviewNotes(reason + (notes != null ? " - " + notes : ""));
        stageRepository.save(stage);

        vCase.setStatus(VerificationCaseStatus.CHANGES_REQUESTED);
        vCase.setCurrentStage(targetStage);
        vCase.setLastReviewedAt(LocalDateTime.now());
        vCase.setNotes("Changes requested on stage " + targetStage + ": " + reason);
        caseRepository.save(vCase);

        Company company = vCase.getCompany();
        company.setStatus("CHANGES_REQUESTED");
        company.setVerificationStatus(VerificationCaseStatus.CHANGES_REQUESTED.name());
        companyRepository.save(company);

        logReviewAction(vCase, reviewer, "CHANGES_REQUESTED", targetStage, notes, reason);
        VerificationAuditEvent auditEvent = logAuditEvent(vCase, reviewer.getEmail(), "CHANGES_REQUESTED", targetStage.name(), "Requested changes on stage " + targetStage + ". Reason: " + reason);

        // Notify Company Owner
        notifyOwner(vCase.getOwnerUser(), NotificationType.VERIFICATION_ACTION_REQUIRED, "Action Required: Company Verification Changes Requested",
                "Our compliance team requested changes for your registration on stage " + targetStage + ". Reason: " + reason,
                vCase, auditEvent);

        sendEmailNotification(vCase, vCase.getOwnerUser(), "Action Required: HirrApp Company Verification Changes Requested",
                EmailType.CHANGES_REQUESTED, auditEvent, Map.of(
                        "name", vCase.getOwnerUser().getName(),
                        "companyName", company.getName(),
                        "caseNumber", vCase.getCaseNumber(),
                        "caseId", vCase.getId(),
                        "stage", targetStage.name(),
                        "reason", reason
                ));

        return vCase;
    }

    @Transactional
    public CompanyVerificationCase requestChangesWithCategory(Long caseId, VerificationStageType targetStage, String category, List<String> requestedFields, String reason, String notes, User reviewer) {
        CompanyVerificationCase vCase = requestChanges(caseId, targetStage, reviewer, reason, notes);

        // Save detailed VerificationChangeRequest
        String fieldsJson = requestedFields != null ? String.join(",", requestedFields) : null;
        VerificationChangeRequest changeRequest = VerificationChangeRequest.builder()
                .verificationCase(vCase)
                .stageType(targetStage)
                .category(category != null ? category : "GENERAL")
                .requestedFields(fieldsJson)
                .reason(reason)
                .requestedBy(reviewer)
                .status("OPEN")
                .build();

        changeRequestRepository.save(changeRequest);
        logAuditEvent(vCase, reviewer.getEmail(), "CHANGE_REQUEST_CREATED", targetStage.name(),
                "Category: " + category + ", Fields: " + fieldsJson + ", Reason: " + reason);

        return vCase;
    }

    @Transactional
    public CompanyVerificationCase escalateCase(Long caseId, User admin, String reason) {
        CompanyVerificationCase vCase = getCaseOrThrow(caseId);
        vCase.setPriority("ESCALATED");
        vCase.setNotes((vCase.getNotes() != null ? vCase.getNotes() + "\n" : "") + "[ESCALATED by " + admin.getEmail() + "]: " + reason);
        vCase = caseRepository.save(vCase);

        VerificationAuditEvent event = logAuditEvent(vCase, admin.getEmail(), "CASE_ESCALATED", vCase.getCurrentStage().name(), "Case escalated: " + reason);
        notifyReviewer(vCase.getAssignedReviewer(), NotificationType.VERIFICATION_REVIEWER_ACTION_REQUIRED,
                "Escalated verification case requires review",
                "An assigned verification case has been escalated and requires review.", vCase, event);
        return vCase;
    }

    @Transactional
    public CompanyVerificationCase assignReviewer(Long caseId, User admin, User reviewer) {
        CompanyVerificationCase vCase = getCaseOrThrow(caseId);
        User currentReviewer = vCase.getAssignedReviewer();
        if (currentReviewer != null && Objects.equals(currentReviewer.getId(), reviewer.getId())) {
            return vCase;
        }
        vCase.setAssignedReviewer(reviewer);
        vCase = caseRepository.save(vCase);

        VerificationAuditEvent event = logAuditEvent(vCase, admin.getEmail(), "REVIEWER_ASSIGNED", vCase.getCurrentStage().name(), "Assigned reviewer: " + reviewer.getEmail());
        NotificationType type = currentReviewer == null
                ? NotificationType.VERIFICATION_CASE_ASSIGNED
                : NotificationType.VERIFICATION_REVIEWER_REASSIGNED;
        notifyReviewer(reviewer, type,
                currentReviewer == null ? "Verification case assigned" : "Verification case reassigned",
                "A verification case has been assigned to you for review.", vCase, event);
        verificationNotificationService.notifyReviewerAssigned(vCase, reviewer, currentReviewer, admin);
        return vCase;
    }

    public void validateStageAccess(CompanyVerificationCase vCase, VerificationStageType targetStage) {
        if (vCase.getStatus() == VerificationCaseStatus.APPROVED) {
            return; // Already approved company, owner has full access
        }

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        VerificationStage target = stages.stream()
                .filter(s -> s.getStageType() == targetStage)
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Stage " + targetStage + " not found"));

        if (target.getSequence() > 1) {
            // Find preceding stage
            VerificationStage previous = stages.stream()
                    .filter(s -> s.getSequence() == target.getSequence() - 1)
                    .findFirst()
                    .orElse(null);

            if (previous != null && previous.getStatus() != VerificationStageStatus.APPROVED) {
                throw new BadRequestException("Stage " + targetStage + " is locked. Preceding stage " + previous.getStageType() + " must be approved first.");
            }
        }
    }

    @Transactional
    public CompanyVerificationCase rejectCase(Long caseId, User reviewer, String reason) {
        CompanyVerificationCase vCase = getCaseOrThrow(caseId);

        vCase.setStatus(VerificationCaseStatus.REJECTED);
        vCase.setRejectionReason(reason);
        vCase.setLastReviewedAt(LocalDateTime.now());
        vCase.setCompletedAt(LocalDateTime.now());
        caseRepository.save(vCase);

        Company company = vCase.getCompany();
        company.setStatus("REJECTED");
        company.setVerificationStatus(VerificationCaseStatus.REJECTED.name());
        companyRepository.save(company);

        logReviewAction(vCase, reviewer, "CASE_REJECTED", null, null, reason);
        VerificationAuditEvent auditEvent = logAuditEvent(vCase, reviewer.getEmail(), "CASE_REJECTED", vCase.getCurrentStage().name(), "Verification case rejected. Reason: " + reason);

        notifyOwner(vCase.getOwnerUser(), NotificationType.COMPANY_VERIFICATION_REJECTED, "Company Verification Update",
                "Your company verification request for " + company.getName() + " could not be approved. Reason: " + reason,
                vCase, auditEvent);

        sendEmailNotification(vCase, vCase.getOwnerUser(), "HirrApp Company Registration Update",
                EmailType.COMPANY_REJECTED, auditEvent, Map.of(
                        "name", vCase.getOwnerUser().getName(),
                        "companyName", company.getName(),
                        "caseNumber", vCase.getCaseNumber(),
                        "caseId", vCase.getId(),
                        "reason", reason
                ));

        verificationNotificationService.notifyApplicationRejected(vCase, reason, reviewer);
        return vCase;
    }

    @Transactional
    public void evaluateWorkflowProgress(CompanyVerificationCase vCase, User actor) {
        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());

        boolean allRequiredApproved = stages.stream()
                .filter(s -> s.isMandatory() && s.isApplicable())
                .allMatch(s -> s.getStatus() == VerificationStageStatus.APPROVED
                        || s.getStatus() == VerificationStageStatus.COMPLETED
                        || s.getStatus() == VerificationStageStatus.NOT_REQUIRED);

        if (allRequiredApproved) {
            activateCompany(vCase, actor);
            return;
        }

        // Unlock FINAL_REVIEW only when its configured prerequisites are satisfied.
        VerificationStage finalStage = stages.stream()
                .filter(s -> "FINAL_REVIEW".equalsIgnoreCase(s.getStageKey())
                        || s.getStageType() == VerificationStageType.FINAL_REVIEW)
                .findFirst().orElse(null);
        if (finalStage != null && finalStage.isApplicable()
                && finalStage.getStatus() == VerificationStageStatus.LOCKED
                && areConfiguredPrerequisitesSatisfied(vCase, finalStage, stages)) {
            finalStage.setStatus(VerificationStageStatus.AVAILABLE);
            stageRepository.save(finalStage);
            vCase.setStatus(VerificationCaseStatus.FINAL_REVIEW);
            vCase.setCurrentStage(finalStage.getStageType());
            caseRepository.save(vCase);
        }
    }

    private void ensureStageApplicable(VerificationStage stage) {
        if (!stage.isApplicable() || stage.getStatus() == VerificationStageStatus.NOT_APPLICABLE) {
            throw new BadRequestException("This verification stage is not applicable to the company.");
        }
    }

    private boolean areConfiguredPrerequisitesSatisfied(CompanyVerificationCase vCase, VerificationStage stage,
                                                         List<VerificationStage> stages) {
        VerificationWorkflowVersion version = vCase.getWorkflowVersionId() != null
                ? workflowVersionRepository.findById(vCase.getWorkflowVersionId())
                    .orElseThrow(() -> new ResourceNotFoundException("The case's bound workflow version is unavailable."))
                : workflowConfigService.getActiveWorkflowVersionEntity();
        VerificationWorkflowStageDefinition definition = version.getStages().stream()
                .filter(candidate -> candidate.getStageKey().equalsIgnoreCase(stage.getStageKey()))
                .findFirst().orElse(null);
        if (definition == null || definition.getPrerequisitesJson() == null || definition.getPrerequisitesJson().isBlank()) {
            return definition != null;
        }
        try {
            List<String> prerequisiteKeys = objectMapper.readValue(definition.getPrerequisitesJson(), new TypeReference<>() {});
            return prerequisiteKeys.stream().allMatch(key -> stages.stream()
                    .filter(candidate -> key.equalsIgnoreCase(candidate.getStageKey()))
                    .anyMatch(candidate -> candidate.getStatus() == VerificationStageStatus.APPROVED
                            || candidate.getStatus() == VerificationStageStatus.COMPLETED
                            || candidate.getStatus() == VerificationStageStatus.NOT_REQUIRED
                            || candidate.getStatus() == VerificationStageStatus.NOT_APPLICABLE));
        } catch (Exception e) {
            throw new BadRequestException("The bound workflow has invalid prerequisite configuration for final review.");
        }
    }

    @Transactional
    public void activateCompany(CompanyVerificationCase vCase, User actor) {
        vCase.setStatus(VerificationCaseStatus.APPROVED);
        vCase.setCompletedAt(LocalDateTime.now());
        vCase.setFinalDecisionAt(LocalDateTime.now());
        vCase.setDecisionReason("All mandatory verification stages satisfied. Company workspace activated.");
        vCase.setLastReviewedAt(LocalDateTime.now());
        caseRepository.save(vCase);

        Company company = vCase.getCompany();
        company.setStatus("ACTIVE");
        company.setVerification("VERIFIED");
        company.setVerificationStatus(VerificationCaseStatus.APPROVED.name());
        companyRepository.save(company);

        onboardingRepository.findByCompanyId(company.getId()).ifPresent(onboarding -> {
            onboarding.setVerificationCompleted(true);
            onboardingRepository.save(onboarding);
        });

        String actorEmail = actor != null ? actor.getEmail() : "system@hyrrapp.com";
        VerificationAuditEvent auditEvent = logAuditEvent(vCase, actorEmail, "COMPANY_ACTIVATED", "FINAL_REVIEW", "Company verification approved and organization workspace activated.");

        notifyOwner(vCase.getOwnerUser(), NotificationType.COMPANY_APPROVED, "Congratulations! Company Workspace Activated",
                "Your organization " + company.getName() + " has been verified. Your Company Owner workspace is now unlocked!",
                vCase, auditEvent);

        sendEmailNotification(vCase, vCase.getOwnerUser(), "Congratulations — Your HirrApp Workspace is Now Active!",
                EmailType.COMPANY_ACTIVATED, auditEvent, Map.of(
                        "name", vCase.getOwnerUser().getName(),
                        "companyName", company.getName(),
                        "caseNumber", vCase.getCaseNumber(),
                        "caseId", vCase.getId()
                ));

        verificationNotificationService.notifyApplicationApproved(vCase, actor);
    }

    @Transactional
    public VerificationAuditEvent logAuditEvent(CompanyVerificationCase vCase, String actorEmail, String action, String stage, String details) {
        VerificationAuditEvent event = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .actorEmail(actorEmail)
                .action(action)
                .stage(stage)
                .details(details)
                .build();
        return auditEventRepository.save(event);
    }

    private void logReviewAction(CompanyVerificationCase vCase, User reviewer, String action, VerificationStageType stageType, String notes, String reason) {
        VerificationReview review = VerificationReview.builder()
                .verificationCase(vCase)
                .reviewer(reviewer)
                .action(action)
                .stageType(stageType)
                .notes(notes)
                .reason(reason)
                .build();
        reviewRepository.save(review);
    }

    private void notifyOwner(User owner, NotificationType type, String title, String message,
                             CompanyVerificationCase verificationCase, VerificationAuditEvent event) {
        notifyReviewer(owner, type, title, message, verificationCase, event);
    }

    private void notifyReviewer(User recipient, NotificationType type, String title, String message,
                                CompanyVerificationCase verificationCase, VerificationAuditEvent event) {
        if (recipient == null || recipient.getId() == null || event == null) return;
        String eventIdentity = event.getId() != null ? event.getId().toString() : event.getCorrelationId();
        if (eventIdentity == null || eventIdentity.isBlank() || verificationCase == null
                || verificationCase.getCompany() == null || verificationCase.getCompany().getId() == null) return;
        try {
            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(type)
                    .title(title)
                    .message(message)
                    .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(verificationCase.getId())
                    .idempotencyKey("tenant:" + verificationCase.getCompany().getId() + ":verification:"
                            + type.name() + ":event:" + eventIdentity + ":recipient:" + recipient.getId())
                    .build();
            notificationService.createNotification(cmd);
        } catch (Exception e) {
            log.warn("Failed to create verification notification; recipientId={}, eventType={}, errorCategory={}",
                    recipient.getId(), type, e.getClass().getSimpleName());
        }
    }

    private void sendEmailNotification(CompanyVerificationCase verificationCase, User owner, String subject,
                                       EmailType emailType, VerificationAuditEvent event, Map<String, Object> vars) {
        try {
            SendEmailRequest request = SendEmailRequest.builder()
                    .userId(owner.getId())
                    .recipientEmail(owner.getEmail())
                    .recipientName(owner.getName())
                    .subject(subject)
                    .emailType(emailType)
                    .templateVariables(vars)
                    .relatedResourceType("VERIFICATION_CASE")
                    .relatedResourceId(vars.get("caseId") instanceof Number n ? n.longValue() : null)
                    .idempotencyKey("tenant:" + verificationCase.getCompany().getId() + ":verification-email:"
                            + emailType.name() + ":event:" + event.getId() + ":recipient:" + owner.getId())
                    .build();
            emailService.sendEmail(request);
        } catch (Exception e) {
            log.warn("Failed to send email to {}: {}", owner.getEmail(), e.getMessage());
        }
    }

    private CompanyVerificationCase getCaseOrThrow(Long caseId) {
        return caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));
    }
}
