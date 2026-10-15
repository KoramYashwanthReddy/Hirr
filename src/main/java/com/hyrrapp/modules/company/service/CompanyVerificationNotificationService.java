package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.websocket.dto.RealtimeEventType;
import com.hyrrapp.modules.websocket.dto.RealtimeMessage;
import com.hyrrapp.modules.websocket.publisher.RealtimePublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Enterprise Communication Dispatcher for Company Verification (Module 24).
 * Coordinates server-side recipient resolution, in-app notifications,
 * reliable asynchronous email generation, template variable isolation,
 * and deterministic notification deduplication.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyVerificationNotificationService {

    private static final String COMPANY_VERIFICATION_APP_PATH = "/app/company-owner/verification/";
    private static final String REVIEWER_VERIFICATION_APP_PATH = "/app/superadmin/verification/";
    private static final String DEFAULT_SUPPORT_URL = "/app/user/help/help.html";

    private final NotificationService notificationService;
    private final EmailCommunicationService emailCommunicationService;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final RealtimePublisher realtimePublisher;
    private final CompanyVerificationCaseRepository caseRepository;
    private final CompanyRepository companyRepository;

    private CompanyVerificationCase reloadCase(CompanyVerificationCase vCase) {
        if (vCase == null || vCase.getId() == null) return vCase;
        return caseRepository.findById(vCase.getId()).orElse(vCase);
    }

    /**
     * 1. Application / Stage Submitted
     */
    @Transactional
    public void notifyApplicationSubmitted(CompanyVerificationCase vCase, String stageKey, User actor) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeStage = stageKey != null ? stageKey : "Initial Review";

        // Notify company contacts
        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Verification stage submitted: " + safeStage;
            String message = "Your verification details for " + safeStage + " have been submitted. Our compliance team will review them.";
            String idempotencyKey = buildIdempotencyKey(company.getId(), "STAGE_SUBMITTED", vCase.getId(), safeStage, recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_STAGE_SUBMITTED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, safeStage,
                    "Application submitted for review", "None at this time. Review in progress.", "Standard SLA");
            dispatchEmail(recipient, EmailType.VERIFICATION_SUBMITTED,
                    "HirrApp — Company Verification Submitted: " + company.getName(), vars, idempotencyKey, vCase.getId());
        }

        // Notify assigned reviewer if one is assigned
        User reviewer = vCase.getAssignedReviewer();
        if (reviewer != null && (actor == null || !reviewer.getId().equals(actor.getId()))) {
            String revTitle = "New submission for review: " + company.getName();
            String revMsg = "Stage " + safeStage + " in case " + vCase.getCaseNumber() + " is ready for compliance review.";
            String revIdempotency = buildIdempotencyKey(company.getId(), "REVIEWER_QUEUE_SUBMITTED", vCase.getId(), safeStage, reviewer.getId());

            dispatchInApp(reviewer, NotificationType.VERIFICATION_STAGE_SUBMITTED, revTitle, revMsg, vCase.getId(), revIdempotency);

            Map<String, Object> revVars = createReviewerEmailVariables(vCase, reviewer, safeStage,
                    "Stage submitted for compliance review", "Conduct stage review and document validation");
            dispatchEmail(reviewer, EmailType.VERIFICATION_SUBMITTED,
                    "Review Queue — Verification Stage Submitted: " + vCase.getCaseNumber(), revVars, revIdempotency, vCase.getId());
        }
    }

    /**
     * 2. Verification Review Started
     */
    @Transactional
    public void notifyReviewStarted(CompanyVerificationCase vCase, String stageKey, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeStage = stageKey != null ? stageKey : "Verification Case";

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Verification review in progress: " + safeStage;
            String message = "A compliance officer has begun reviewing " + safeStage + " for " + company.getName() + ".";
            String idempotencyKey = buildIdempotencyKey(company.getId(), "REVIEW_STARTED", vCase.getId(), safeStage, recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_STARTED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, safeStage,
                    "Under compliance review", "None. Our team is actively reviewing your evidence.", "Under Review");
            dispatchEmail(recipient, EmailType.VERIFICATION_REVIEW_STARTED,
                    "HirrApp — Verification Review In Progress: " + company.getName(), vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 3. Additional Information / Changes Requested
     */
    @Transactional
    public void notifyChangesRequested(CompanyVerificationCase vCase, String stageKey, String reason,
                                       String actionRequired, Long documentId, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeStage = stageKey != null ? stageKey : "Verification Case";
        String safeAction = StringUtils.hasText(actionRequired) ? actionRequired : reason;

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Action required: Verification changes requested for " + safeStage;
            String message = "The compliance team requested additional information: " + safeAction;
            String idempotencyKey = buildIdempotencyKey(company.getId(), "CHANGES_REQUESTED", vCase.getId(), safeStage, recipient.getId())
                    + ":t:" + System.currentTimeMillis() / 60000; // windowed for subsequent correction requests

            dispatchInApp(recipient, NotificationType.CORRECTION_REQUEST_CREATED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, safeStage,
                    "Action Required", safeAction, "Immediate action requested");
            vars.put("actionRequired", safeAction);
            vars.put("notes", reason);

            dispatchEmail(recipient, EmailType.COMPANY_VERIFICATION_ACTION_REQUIRED,
                    "Action Required: Information Needed to Verify " + company.getName(), vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 4. Document Rejected / Quarantined
     */
    @Transactional
    public void notifyDocumentRejected(CompanyVerificationCase vCase, VerificationDocument doc, String reason, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String docType = doc != null && doc.getDocumentType() != null ? doc.getDocumentType().name() : "Verification Document";
        String safeReason = StringUtils.hasText(reason) ? reason : "Document could not be validated. Please upload a clear replacement.";

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Document update requested: " + docType;
            String message = "The uploaded " + docType + " requires replacement: " + safeReason;
            String idempotencyKey = buildIdempotencyKey(company.getId(), "DOC_REJECTED", vCase.getId(),
                    (doc != null ? doc.getId().toString() : "0"), recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_ACTION_REQUIRED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, docType,
                    "Document Replacement Required", "Please upload an updated and verified document: " + safeReason, "Immediate");
            vars.put("actionRequired", "Replace document: " + docType + ". " + safeReason);

            dispatchEmail(recipient, EmailType.DOCUMENT_REJECTED,
                    "HirrApp — Verification Document Update Requested: " + company.getName(), vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 5. Application Resubmitted after corrections
     */
    @Transactional
    public void notifyApplicationResubmitted(CompanyVerificationCase vCase, String stageKey, String notes, User actor) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeStage = stageKey != null ? stageKey : "Verification Case";

        // Company Owner receipt
        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Verification resubmitted: " + safeStage;
            String message = "Your updated details for " + safeStage + " have been resubmitted for review.";
            String idempotencyKey = buildIdempotencyKey(company.getId(), "STAGE_RESUBMITTED", vCase.getId(), safeStage, recipient.getId())
                    + ":t:" + System.currentTimeMillis() / 60000;

            dispatchInApp(recipient, NotificationType.VERIFICATION_RESUBMITTED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, safeStage,
                    "Resubmission Under Review", "None. Updates received by compliance team.", "Standard SLA");
            dispatchEmail(recipient, EmailType.VERIFICATION_RESUBMITTED,
                    "HirrApp — Verification Updates Resubmitted: " + company.getName(), vars, idempotencyKey, vCase.getId());
        }

        // Assigned Reviewer notification
        User reviewer = resolveFreshReviewer(vCase);
        if (reviewer != null && (actor == null || !reviewer.getId().equals(actor.getId()))) {
            String revTitle = "Company resubmission: " + company.getName();
            String revMsg = "Corrections have been submitted for " + safeStage + " on case " + vCase.getCaseNumber() + ".";
            String revIdempotency = buildIdempotencyKey(company.getId(), "REVIEWER_RESUBMISSION", vCase.getId(), safeStage, reviewer.getId())
                    + ":t:" + System.currentTimeMillis() / 60000;

            dispatchInApp(reviewer, NotificationType.VERIFICATION_RESUBMITTED, revTitle, revMsg, vCase.getId(), revIdempotency);

            Map<String, Object> revVars = createReviewerEmailVariables(vCase, reviewer, safeStage,
                    "Applicant submitted requested updates", "Resume review of corrected stage details");
            dispatchEmail(reviewer, EmailType.VERIFICATION_RESUBMITTED,
                    "Review Queue — Corrections Resubmitted: " + vCase.getCaseNumber(), revVars, revIdempotency, vCase.getId());
        }
    }

    /**
     * 6. Application Approved
     */
    @Transactional
    public void notifyApplicationApproved(CompanyVerificationCase vCase, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Congratulations! Company Workspace Verified";
            String message = "Your organization " + company.getName() + " has been verified. All recruitment features are unlocked!";
            String idempotencyKey = buildIdempotencyKey(company.getId(), "CASE_APPROVED", vCase.getId(), "ALL", recipient.getId());

            dispatchInApp(recipient, NotificationType.COMPANY_APPROVED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, "Complete",
                    "Approved & Active", "Your workspace is ready. You can now post jobs and hire talent.", "Active");
            dispatchEmail(recipient, EmailType.COMPANY_APPROVED,
                    "Congratulations — " + company.getName() + " is Verified on HirrApp!", vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 7. Application Rejected
     */
    @Transactional
    public void notifyApplicationRejected(CompanyVerificationCase vCase, String reason, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeReason = StringUtils.hasText(reason) ? reason : "Application did not meet verification criteria.";

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Company verification decision: " + company.getName();
            String message = "Your verification request could not be approved at this time: " + safeReason;
            String idempotencyKey = buildIdempotencyKey(company.getId(), "CASE_REJECTED", vCase.getId(), "ALL", recipient.getId());

            dispatchInApp(recipient, NotificationType.COMPANY_VERIFICATION_REJECTED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, "Review Completed",
                    "Not Approved", "Review feedback and contact support if you believe this was an error.", "Closed");
            vars.put("actionRequired", safeReason);
            vars.put("rejectionReason", safeReason);
            dispatchEmail(recipient, EmailType.COMPANY_REJECTED,
                    "HirrApp — Company Verification Decision for " + company.getName(), vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 8. Reviewer Assigned / Reassigned
     */
    @Transactional
    public void notifyReviewerAssigned(CompanyVerificationCase vCase, User newReviewer, User previousReviewer, User actor) {
        if (vCase == null || newReviewer == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        boolean isReassignment = previousReviewer != null && !previousReviewer.getId().equals(newReviewer.getId());

        String title = isReassignment ? "Verification case reassigned: " + vCase.getCaseNumber()
                : "Verification case assigned: " + vCase.getCaseNumber();
        String message = "Case " + vCase.getCaseNumber() + " for " + company.getName() + " has been assigned to you for review.";
        String idempotencyKey = buildIdempotencyKey(company.getId(), isReassignment ? "REASSIGNED" : "ASSIGNED",
                vCase.getId(), "REVIEWER", newReviewer.getId());

        NotificationType type = isReassignment
                ? NotificationType.VERIFICATION_REVIEWER_REASSIGNED
                : NotificationType.VERIFICATION_CASE_ASSIGNED;

        dispatchInApp(newReviewer, type, title, message, vCase.getId(), idempotencyKey);

        Map<String, Object> vars = createReviewerEmailVariables(vCase, newReviewer,
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "Initial Stage",
                isReassignment ? "Case Reassigned to You" : "New Assignment",
                "Begin compliance review of case documentation");
        dispatchEmail(newReviewer, isReassignment ? EmailType.VERIFICATION_REASSIGNED : EmailType.VERIFICATION_ASSIGNED,
                "HirrApp Compliance — " + (isReassignment ? "Case Reassigned: " : "New Assignment: ") + vCase.getCaseNumber(),
                vars, idempotencyKey, vCase.getId());
    }

    /**
     * 9. Approaching Deadline Reminder
     */
    @Transactional
    public void notifyDeadlineApproaching(CompanyVerificationCase vCase, LocalDateTime deadline, long hoursRemaining) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        User reviewer = resolveFreshReviewer(vCase);
        if (reviewer == null) return;

        Company company = vCase.getCompany();
        String deadlineStr = deadline != null ? deadline.format(DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm")) : "Approaching";
        String title = "Deadline approaching: " + vCase.getCaseNumber();
        String message = "Case " + vCase.getCaseNumber() + " for " + company.getName()
                + " is approaching its review deadline in " + Math.max(1, hoursRemaining) + " hours.";
        String idempotencyKey = buildIdempotencyKey(company.getId(), "DEADLINE_REMINDER", vCase.getId(),
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "STAGE", reviewer.getId());

        dispatchInApp(reviewer, NotificationType.VERIFICATION_SLA_WARNING, title, message, vCase.getId(), idempotencyKey);

        Map<String, Object> vars = createReviewerEmailVariables(vCase, reviewer,
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "Verification",
                "Approaching Deadline (" + hoursRemaining + "h left)",
                "Complete stage review before " + deadlineStr);
        vars.put("deadline", deadlineStr);

        dispatchEmail(reviewer, EmailType.VERIFICATION_DEADLINE_APPROACHING,
                "Urgent SLA Warning — Verification Review Deadline Approaching: " + vCase.getCaseNumber(),
                vars, idempotencyKey, vCase.getId());
    }

    /**
     * 10. Overdue / SLA Breached
     */
    @Transactional
    public void notifyCaseOverdue(CompanyVerificationCase vCase, LocalDateTime deadline, long overdueHours) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String deadlineStr = deadline != null ? deadline.format(DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm")) : "Exceeded";

        Set<User> recipients = new HashSet<>();
        User reviewer = resolveFreshReviewer(vCase);
        if (reviewer != null) {
            recipients.add(reviewer);
        }

        // Also resolve compliance administrators
        recipients.addAll(resolveComplianceAdministrators());

        for (User recipient : recipients) {
            String title = "Overdue: Verification SLA breached for " + vCase.getCaseNumber();
            String message = "Case " + vCase.getCaseNumber() + " for " + company.getName()
                    + " has exceeded its review SLA by " + Math.max(1, overdueHours) + " hours.";
            String idempotencyKey = buildIdempotencyKey(company.getId(), "SLA_BREACHED", vCase.getId(),
                    vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "STAGE", recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_SLA_BREACHED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createReviewerEmailVariables(vCase, recipient,
                    vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "Verification",
                    "SLA Breached (" + overdueHours + "h overdue)",
                    "Urgent resolution required. Take immediate review action or escalate.");
            vars.put("deadline", "Deadline was: " + deadlineStr);

            dispatchEmail(recipient, EmailType.VERIFICATION_OVERDUE,
                    "Urgent SLA Breach — Verification Overdue: " + vCase.getCaseNumber(),
                    vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 11. Verification Escalated
     */
    @Transactional
    public void notifyCaseEscalated(CompanyVerificationCase vCase, String reason, User newReviewer, User actor) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeReason = StringUtils.hasText(reason) ? reason : "Case escalated by management.";

        Set<User> recipients = new HashSet<>();
        if (newReviewer != null) {
            recipients.add(newReviewer);
        } else {
            User reviewer = resolveFreshReviewer(vCase);
            if (reviewer != null) {
                recipients.add(reviewer);
            }
        }
        recipients.addAll(resolveComplianceAdministrators());

        for (User recipient : recipients) {
            if (actor != null && recipient.getId().equals(actor.getId())) {
                continue; // do not echo to escalator
            }
            String title = "Escalation: Verification Case " + vCase.getCaseNumber();
            String message = "Case " + vCase.getCaseNumber() + " (" + company.getName() + ") has been escalated: " + safeReason;
            String idempotencyKey = buildIdempotencyKey(company.getId(), "CASE_ESCALATED", vCase.getId(),
                    vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "ALL", recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_ESCALATED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createReviewerEmailVariables(vCase, recipient,
                    vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "Escalated",
                    "Case Escalated", "Expedited review and management resolution required: " + safeReason);
            vars.put("notes", safeReason);

            dispatchEmail(recipient, EmailType.VERIFICATION_ESCALATED,
                    "High Priority Escalation — Verification Case " + vCase.getCaseNumber(),
                    vars, idempotencyKey, vCase.getId());
        }
    }

    /**
     * 12. Reverification Required
     */
    @Transactional
    public void notifyReverificationRequired(CompanyVerificationCase vCase, String reason, User reviewer) {
        if (vCase == null) return;
        vCase = reloadCase(vCase);
        Company company = vCase.getCompany();
        String safeReason = StringUtils.hasText(reason) ? reason : "Periodic compliance reverification is required.";

        Set<User> companyRecipients = resolveAuthorizedCompanyRecipients(vCase, null);
        for (User recipient : companyRecipients) {
            String title = "Reverification required for " + company.getName();
            String message = "Your organization requires compliance reverification: " + safeReason;
            String idempotencyKey = buildIdempotencyKey(company.getId(), "REVERIFICATION_REQUIRED", vCase.getId(), "ALL", recipient.getId());

            dispatchInApp(recipient, NotificationType.VERIFICATION_REVERIFICATION_REQUIRED, title, message, vCase.getId(), idempotencyKey);

            Map<String, Object> vars = createCompanyEmailVariables(vCase, recipient, "Reverification",
                    "Reverification Required", "Sign in to review and refresh company credentials: " + safeReason, "30 Days");
            vars.put("actionRequired", safeReason);

            dispatchEmail(recipient, EmailType.VERIFICATION_REVERIFICATION_REQUIRED,
                    "Action Required: Company Reverification for " + company.getName(), vars, idempotencyKey, vCase.getId());
        }
    }

    // =========================================================================
    // HELPER METHODS: RECIPIENT RESOLUTION & DISPATCH
    // =========================================================================

    private User resolveFreshReviewer(CompanyVerificationCase vCase) {
        if (vCase == null || vCase.getAssignedReviewer() == null) return null;
        return userRepository.findById(vCase.getAssignedReviewer().getId()).orElse(vCase.getAssignedReviewer());
    }

    /**
     * Resolves all authorized company contacts (Owner + Company Admins),
     * ensuring tenant isolation and filtering out inactive accounts.
     */
    public Set<User> resolveAuthorizedCompanyRecipients(CompanyVerificationCase vCase, User excludeActor) {
        Set<User> recipients = new LinkedHashSet<>();
        if (vCase == null) {
            return recipients;
        }
        vCase = reloadCase(vCase);
        if (vCase == null || vCase.getCompany() == null) {
            return recipients;
        }

        // 1. Case Owner User
        User owner = vCase.getOwnerUser();
        if (owner != null && (excludeActor == null || !owner.getId().equals(excludeActor.getId()))) {
            userRepository.findById(owner.getId()).ifPresent(freshOwner -> {
                if (freshOwner.isActive()) {
                    recipients.add(freshOwner);
                }
            });
        }

        // 2. Persisted active company members with OWNER or ADMIN role
        try {
            Long companyId = vCase.getCompany().getId();
            List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
            if (members != null) {
                for (CompanyMember member : members) {
                    if (member.getStatus() == CompanyMemberStatus.ACTIVE
                            && (member.getRole() == CompanyRole.COMPANY_OWNER || member.getRole() == CompanyRole.COMPANY_ADMIN)) {
                        User user = member.getUser();
                        if (user != null && (excludeActor == null || !user.getId().equals(excludeActor.getId()))) {
                            userRepository.findById(user.getId()).ifPresent(freshUser -> {
                                if (freshUser.isActive()) {
                                    recipients.add(freshUser);
                                }
                            });
                        }
                    }
                }
            }
        } catch (Exception ex) {
            log.debug("Fallback resolving company members: {}", ex.getMessage());
        }

        return recipients;
    }

    /**
     * Resolves compliance staff and administrators.
     */
    private Set<User> resolveComplianceAdministrators() {
        Set<User> admins = new HashSet<>();
        try {
            List<User> list = userRepository.findAll();
            for (User u : list) {
                if (u.isActive() && (u.getRole() == Role.ADMIN || u.getRole() == Role.SUPER_ADMIN || u.getRole() == Role.MODERATOR)) {
                    admins.add(u);
                }
            }
        } catch (Exception e) {
            log.warn("Failed to resolve compliance administrators: {}", e.getMessage());
        }
        return admins;
    }

    private void dispatchInApp(User recipient, NotificationType type, String title, String message, Long caseId, String idempotencyKey) {
        try {
            String safeTitle = escapeHtml(title);
            String safeMessage = escapeHtml(message);

            CreateNotificationCommand cmd = CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(type)
                    .title(safeTitle)
                    .message(safeMessage)
                    .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(caseId)
                    .idempotencyKey(idempotencyKey)
                    .build();

            notificationService.createNotification(cmd);

            // Also publish real-time event if connected
            if (realtimePublisher != null && recipient.getEmail() != null) {
                realtimePublisher.publishToUser(recipient.getEmail(), RealtimeMessage.builder()
                        .eventType(RealtimeEventType.NOTIFICATION_RECEIVED)
                        .aggregateType("VERIFICATION_CASE")
                        .aggregateId(caseId)
                        .data(Map.of("title", safeTitle, "message", safeMessage, "type", type.name()))
                        .build());
            }
        } catch (Exception ex) {
            log.warn("In-app notification dispatch failed for user {}: {}", recipient.getId(), ex.getMessage());
        }
    }

    private void dispatchEmail(User recipient, EmailType type, String subject, Map<String, Object> vars, String idempotencyKey, Long caseId) {
        try {
            SendEmailRequest request = SendEmailRequest.builder()
                    .userId(recipient.getId())
                    .recipientEmail(recipient.getEmail())
                    .recipientName(StringUtils.hasText(recipient.getName()) ? recipient.getName() : recipient.getEmail())
                    .emailType(type)
                    .subject(subject)
                    .templateVariables(vars)
                    .relatedResourceType("VERIFICATION_CASE")
                    .relatedResourceId(caseId)
                    .idempotencyKey(idempotencyKey + ":email")
                    .build();

            emailCommunicationService.sendEmail(request);
        } catch (Exception ex) {
            log.warn("Email notification queueing failed for recipient {}: {}", recipient.getEmail(), ex.getMessage());
        }
    }

    private Map<String, Object> createCompanyEmailVariables(CompanyVerificationCase vCase, User recipient,
                                                            String stageOrCategory, String status,
                                                            String actionRequired, String deadline) {
        Map<String, Object> vars = new HashMap<>();
        String candidateName = StringUtils.hasText(recipient.getName()) ? recipient.getName() : "Workspace Administrator";
        String compName = vCase.getCompany() != null ? vCase.getCompany().getName() : "Your Company";
        String caseNum = vCase.getCaseNumber() != null ? vCase.getCaseNumber() : ("CASE-" + vCase.getId());

        vars.put("name", candidateName);
        vars.put("userName", candidateName);
        vars.put("toEmail", recipient.getEmail());
        vars.put("companyName", compName);
        vars.put("caseNumber", caseNum);
        vars.put("status", status);
        vars.put("actionRequired", actionRequired);
        vars.put("deadline", deadline);
        vars.put("verificationLink", COMPANY_VERIFICATION_APP_PATH);
        vars.put("supportUrl", DEFAULT_SUPPORT_URL);
        vars.put("noticePriority", "Official Notice");
        vars.put("noticeTitle", compName + " — Verification Status Update");
        vars.put("noticeRef", "VNT-" + (vCase.getId() != null ? vCase.getId() : "0") + "-" + (System.currentTimeMillis() % 10000));
        vars.put("htmlMessage", "<p style=\"margin:0; font-size:15px; color:#334155; line-height:1.7;\">"
                + "Updates have been recorded for your verification stage: <strong>" + escapeHtml(stageOrCategory) + "</strong>. "
                + "Please sign in to your authenticated organization dashboard to review details.</p>");
        return vars;
    }

    private Map<String, Object> createReviewerEmailVariables(CompanyVerificationCase vCase, User reviewer,
                                                             String stageName, String status, String requiredAction) {
        Map<String, Object> vars = new HashMap<>();
        String reviewerName = StringUtils.hasText(reviewer.getName()) ? reviewer.getName() : "Compliance Officer";
        String compName = vCase.getCompany() != null ? vCase.getCompany().getName() : "Company";
        String caseNum = vCase.getCaseNumber() != null ? vCase.getCaseNumber() : ("CASE-" + vCase.getId());

        vars.put("name", reviewerName);
        vars.put("userName", reviewerName);
        vars.put("toEmail", reviewer.getEmail());
        vars.put("companyName", compName);
        vars.put("caseNumber", caseNum);
        vars.put("status", status);
        vars.put("actionRequired", requiredAction);
        vars.put("deadline", "Per Assigned SLA");
        vars.put("verificationLink", REVIEWER_VERIFICATION_APP_PATH + "?caseId=" + vCase.getId());
        vars.put("supportUrl", DEFAULT_SUPPORT_URL);
        vars.put("noticePriority", "Compliance Review");
        vars.put("noticeTitle", "Review Queue Notice: " + caseNum);
        vars.put("noticeRef", "REV-" + vCase.getId() + "-" + (System.currentTimeMillis() % 10000));
        vars.put("htmlMessage", "<p style=\"margin:0; font-size:15px; color:#334155; line-height:1.7;\">"
                + "Verification action pending for <strong>" + escapeHtml(compName) + "</strong> (Stage: "
                + escapeHtml(stageName) + "). Review queue link below.</p>");
        return vars;
    }

    private String buildIdempotencyKey(Long tenantId, String eventType, Long caseId, String stageKey, Long recipientId) {
        return "tenant:" + tenantId + ":verification-notif:" + eventType + ":case:" + caseId
                + (stageKey != null ? ":stage:" + stageKey : "") + ":recipient:" + recipientId;
    }

    private String escapeHtml(String value) {
        return value == null ? "" : value.replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }
}
