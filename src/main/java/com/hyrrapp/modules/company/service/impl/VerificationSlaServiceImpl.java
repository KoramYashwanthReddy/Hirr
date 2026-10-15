package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.CompanyVerificationNotificationService;
import com.hyrrapp.modules.company.service.CompanyWorkflowEngineService;
import com.hyrrapp.modules.company.service.VerificationSlaCalculator;
import com.hyrrapp.modules.company.service.VerificationSlaPolicyService;
import com.hyrrapp.modules.company.service.VerificationSlaService;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class VerificationSlaServiceImpl implements VerificationSlaService {

    private final VerificationCaseSlaTrackerRepository trackerRepository;
    private final VerificationSlaPolicyRepository policyRepository;
    private final VerificationEscalationHistoryRepository escalationHistoryRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final UserRepository userRepository;
    private final VerificationSlaPolicyService policyService;
    private final VerificationSlaCalculator slaCalculator;
    private final NotificationService notificationService;
    private final CompanyWorkflowEngineService workflowEngine;
    private final CompanyVerificationNotificationService verificationNotificationService;

    @Override
    @Transactional
    public VerificationCaseSlaTracker initializeOrUpdateCaseSla(CompanyVerificationCase vCase) {
        if (vCase == null || vCase.getId() == null) {
            throw new BadRequestException("Verification case cannot be null");
        }

        VerificationSlaPolicy policy = policyService.resolvePolicyForCase(vCase);
        VerificationCaseSlaTracker tracker = trackerRepository.findByVerificationCaseId(vCase.getId())
                .orElse(null);

        LocalDateTime now = LocalDateTime.now();

        if (tracker == null) {
            LocalDateTime startTime = vCase.getSubmittedAt() != null ? vCase.getSubmittedAt() : now;
            LocalDateTime deadline = slaCalculator.calculateDeadline(
                    startTime,
                    policy.getTargetDurationHours(),
                    policy.getDurationType(),
                    policy.getBusinessHoursStart(),
                    policy.getBusinessHoursEnd()
            );

            tracker = VerificationCaseSlaTracker.builder()
                    .verificationCase(vCase)
                    .policy(policy)
                    .slaStartTime(startTime)
                    .slaDeadline(deadline)
                    .status(VerificationSlaStatus.ON_TRACK)
                    .escalationLevel(VerificationEscalationLevel.NONE)
                    .reminderSent(false)
                    .escalated(false)
                    .paused(false)
                    .build();

            tracker = trackerRepository.save(tracker);
            log.info("Initialized SLA tracker for case {} with deadline: {}", vCase.getCaseNumber(), deadline);
        } else if (!tracker.isPaused() && tracker.getStatus() != VerificationSlaStatus.COMPLETED) {
            // Update policy if case priority changed
            tracker.setPolicy(policy);
            if (tracker.getActualCompletedAt() == null) {
                LocalDateTime updatedDeadline = slaCalculator.calculateDeadline(
                        tracker.getSlaStartTime(),
                        policy.getTargetDurationHours(),
                        policy.getDurationType(),
                        policy.getBusinessHoursStart(),
                        policy.getBusinessHoursEnd()
                );
                if (tracker.getTotalPausedDurationMinutes() > 0) {
                    updatedDeadline = updatedDeadline.plusMinutes(tracker.getTotalPausedDurationMinutes());
                }
                tracker.setSlaDeadline(updatedDeadline);
            }
            tracker = trackerRepository.save(tracker);
        }

        return tracker;
    }

    @Override
    @Transactional
    public CaseSlaDetailResponse getCaseSla(Long caseId) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));

        VerificationCaseSlaTracker tracker = trackerRepository.findByVerificationCaseId(caseId)
                .orElseGet(() -> initializeOrUpdateCaseSla(vCase));

        return toDetailResponse(tracker);
    }

    @Override
    @Transactional(readOnly = true)
    public SlaDashboardSummaryResponse getSlaDashboardSummary() {
        LocalDateTime now = LocalDateTime.now();

        List<VerificationCaseSlaTracker> allTrackers = trackerRepository.findAll();

        long totalActive = 0;
        long onTrack = 0;
        long approaching = 0;
        long overdue = 0;
        long escalated = 0;
        long paused = 0;
        long completed = 0;

        List<CaseSlaDetailResponse> approachingCases = new ArrayList<>();
        List<CaseSlaDetailResponse> overdueCases = new ArrayList<>();
        List<CaseSlaDetailResponse> escalatedCases = new ArrayList<>();

        for (VerificationCaseSlaTracker t : allTrackers) {
            VerificationSlaStatus status = t.getStatus();

            if (status == VerificationSlaStatus.COMPLETED) {
                completed++;
                continue;
            }

            totalActive++;

            if (t.isPaused()) {
                paused++;
            } else if (t.isEscalated() || status == VerificationSlaStatus.ESCALATED) {
                escalated++;
                escalatedCases.add(toDetailResponse(t));
            } else if (now.isAfter(t.getSlaDeadline()) || status == VerificationSlaStatus.OVERDUE) {
                overdue++;
                overdueCases.add(toDetailResponse(t));
            } else {
                int reminderHours = t.getPolicy() != null ? t.getPolicy().getReminderThresholdHours() : 12;
                long remainingMins = slaCalculator.calculateRemainingMinutes(now, t.getSlaDeadline());
                if (remainingMins <= reminderHours * 60L) {
                    approaching++;
                    approachingCases.add(toDetailResponse(t));
                } else {
                    onTrack++;
                }
            }
        }

        return SlaDashboardSummaryResponse.builder()
                .totalActiveCases(totalActive)
                .onTrackCount(onTrack)
                .approachingDeadlineCount(approaching)
                .overdueCount(overdue)
                .escalatedCount(escalated)
                .pausedCount(paused)
                .completedCount(completed)
                .approachingCases(approachingCases)
                .overdueCases(overdueCases)
                .escalatedCases(escalatedCases)
                .build();
    }

    @Override
    @Transactional
    public CaseSlaDetailResponse manualEscalateCase(Long caseId, ManualEscalationRequest request, User actor) {
        if (request == null || request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new BadRequestException("Escalation justification reason is mandatory");
        }

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));
        final CompanyVerificationCase targetCase = vCase;

        if (vCase.getStatus() == VerificationCaseStatus.APPROVED || vCase.getStatus() == VerificationCaseStatus.REJECTED) {
            throw new BadRequestException("Cannot escalate a completed verification case (Status: " + vCase.getStatus() + ")");
        }

        VerificationCaseSlaTracker tracker = trackerRepository.findByVerificationCaseId(caseId)
                .orElseGet(() -> initializeOrUpdateCaseSla(targetCase));

        User previousReviewer = vCase.getAssignedReviewer();
        User newReviewer = null;

        // If target reviewer reassignment requested
        if (request.getTargetReviewerUserId() != null) {
            newReviewer = userRepository.findById(request.getTargetReviewerUserId())
                    .orElseThrow(() -> new ResourceNotFoundException("Target reviewer user not found: " + request.getTargetReviewerUserId()));

            if (newReviewer.getRole() != Role.ADMIN && newReviewer.getRole() != Role.SUPER_ADMIN) {
                throw new BadRequestException("Target reviewer must have an administrative reviewer role");
            }

            vCase = workflowEngine.assignReviewer(caseId, actor, newReviewer);
        }

        // Elevate case priority
        vCase.setPriority("ESCALATED");
        String noteEntry = "[MANUAL ESCALATION by " + actor.getEmail() + "]: " + request.getReason().trim();
        vCase.setNotes(vCase.getNotes() != null ? vCase.getNotes() + "\n" + noteEntry : noteEntry);
        vCase = caseRepository.save(vCase);

        // Update Tracker
        tracker.setEscalated(true);
        tracker.setEscalatedAt(LocalDateTime.now());
        tracker.setStatus(VerificationSlaStatus.ESCALATED);
        tracker.setEscalationLevel(VerificationEscalationLevel.LEVEL_2);
        tracker = trackerRepository.save(tracker);

        // Log escalation history
        VerificationEscalationHistory history = VerificationEscalationHistory.builder()
                .verificationCase(vCase)
                .escalationLevel(VerificationEscalationLevel.LEVEL_2)
                .triggerType(VerificationEscalationTriggerType.MANUAL)
                .actorEmail(actor.getEmail())
                .actorUserId(actor.getId())
                .reason(request.getReason().trim())
                .previousReviewerEmail(previousReviewer != null ? previousReviewer.getEmail() : null)
                .newReviewerEmail(newReviewer != null ? newReviewer.getEmail() : (previousReviewer != null ? previousReviewer.getEmail() : null))
                .actionTaken(newReviewer != null ? "REASSIGNED_AND_ESCALATED" : "PRIORITY_ESCALATED")
                .build();
        escalationHistoryRepository.save(history);

        // Audit Event
        VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                .verificationCase(vCase)
                .actorEmail(actor.getEmail())
                .actorId(actor.getId())
                .actorType(actor.getRole().name())
                .action("CASE_MANUAL_ESCALATED")
                .stage(vCase.getCurrentStage().name())
                .previousStatus(tracker.getStatus().name())
                .newStatus(VerificationSlaStatus.ESCALATED.name())
                .reason(request.getReason().trim())
                .details("Case manually escalated by " + actor.getEmail() + ". " +
                        (newReviewer != null ? "Reassigned to: " + newReviewer.getEmail() : ""))
                .build();
        auditEventRepository.save(auditEvent);

        // Send durable notification to reviewer
        User recipient = newReviewer != null ? newReviewer : previousReviewer;
        if (recipient != null) {
            notificationService.createNotification(CreateNotificationCommand.builder()
                    .userId(recipient.getId())
                    .type(NotificationType.VERIFICATION_SLA_BREACHED)
                    .title("Urgent: Verification Case Escalated")
                    .message("Case " + vCase.getCaseNumber() + " for " + vCase.getCompany().getName() +
                            " has been manually escalated: " + request.getReason())
                    .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                    .relatedResourceId(vCase.getId())
                    .idempotencyKey("tenant:" + vCase.getCompany().getId() + ":sla-escalated:case:" + vCase.getId() + ":recipient:" + recipient.getId())
                    .build());
        }
        verificationNotificationService.notifyCaseEscalated(vCase, request.getReason(), newReviewer, actor);

        return toDetailResponse(tracker);
    }

    @Override
    @Transactional
    public CaseSlaDetailResponse pauseSla(Long caseId, String reason, User actor) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));

        VerificationCaseSlaTracker tracker = trackerRepository.findByVerificationCaseId(caseId)
                .orElseGet(() -> initializeOrUpdateCaseSla(vCase));

        if (!tracker.isPaused() && tracker.getStatus() != VerificationSlaStatus.COMPLETED) {
            tracker.setPaused(true);
            tracker.setPausedAt(LocalDateTime.now());
            tracker.setStatus(VerificationSlaStatus.PAUSED);
            tracker = trackerRepository.save(tracker);

            VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                    .verificationCase(vCase)
                    .actorEmail(actor.getEmail())
                    .actorId(actor.getId())
                    .actorType(actor.getRole().name())
                    .action("SLA_PAUSED")
                    .stage(vCase.getCurrentStage().name())
                    .reason(reason)
                    .details("SLA timer paused: " + reason)
                    .build();
            auditEventRepository.save(auditEvent);
        }

        return toDetailResponse(tracker);
    }

    @Override
    @Transactional
    public CaseSlaDetailResponse resumeSla(Long caseId, User actor) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));

        VerificationCaseSlaTracker tracker = trackerRepository.findByVerificationCaseId(caseId)
                .orElseGet(() -> initializeOrUpdateCaseSla(vCase));

        if (tracker.isPaused()) {
            LocalDateTime now = LocalDateTime.now();
            long pausedMinutes = 0L;
            if (tracker.getPausedAt() != null) {
                pausedMinutes = Duration.between(tracker.getPausedAt(), now).toMinutes();
            }

            tracker.setTotalPausedDurationMinutes(tracker.getTotalPausedDurationMinutes() + pausedMinutes);
            // Extend deadline by paused time
            tracker.setSlaDeadline(tracker.getSlaDeadline().plusMinutes(pausedMinutes));
            tracker.setPaused(false);
            tracker.setPausedAt(null);

            // Re-evaluate current status
            VerificationSlaStatus recomputedStatus = slaCalculator.determineStatus(
                    now,
                    tracker.getSlaDeadline(),
                    tracker.getPolicy() != null ? tracker.getPolicy().getReminderThresholdHours() : 12,
                    false,
                    false,
                    tracker.isEscalated()
            );
            tracker.setStatus(recomputedStatus);
            tracker = trackerRepository.save(tracker);

            VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                    .verificationCase(vCase)
                    .actorEmail(actor.getEmail())
                    .actorId(actor.getId())
                    .actorType(actor.getRole().name())
                    .action("SLA_RESUMED")
                    .stage(vCase.getCurrentStage().name())
                    .details("SLA timer resumed after " + pausedMinutes + " minutes pause. New deadline: " + tracker.getSlaDeadline())
                    .build();
            auditEventRepository.save(auditEvent);
        }

        return toDetailResponse(tracker);
    }

    @Override
    @Transactional
    public void completeSla(Long caseId) {
        trackerRepository.findByVerificationCaseId(caseId).ifPresent(tracker -> {
            tracker.setStatus(VerificationSlaStatus.COMPLETED);
            tracker.setActualCompletedAt(LocalDateTime.now());
            trackerRepository.save(tracker);
            log.info("SLA marked completed for case ID {}", caseId);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<EscalationHistoryDto> getCaseEscalationHistory(Long caseId) {
        return escalationHistoryRepository.findByVerificationCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(h -> EscalationHistoryDto.builder()
                        .id(h.getId())
                        .caseId(h.getVerificationCase().getId())
                        .caseNumber(h.getVerificationCase().getCaseNumber())
                        .escalationLevel(h.getEscalationLevel())
                        .triggerType(h.getTriggerType())
                        .actorEmail(h.getActorEmail())
                        .actorUserId(h.getActorUserId())
                        .reason(h.getReason())
                        .previousReviewerEmail(h.getPreviousReviewerEmail())
                        .newReviewerEmail(h.getNewReviewerEmail())
                        .actionTaken(h.getActionTaken())
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public int evaluateSlaForActiveCases() {
        LocalDateTime now = LocalDateTime.now();

        List<VerificationCaseSlaTracker> activeTrackers = trackerRepository.findActiveTrackersForEvaluation(
                List.of(VerificationSlaStatus.ON_TRACK, VerificationSlaStatus.APPROACHING_DEADLINE)
        );

        int evaluatedCount = 0;

        for (VerificationCaseSlaTracker tracker : activeTrackers) {
            CompanyVerificationCase vCase = tracker.getVerificationCase();
            if (vCase == null) continue;

            // If terminal state reached in lifecycle, mark completed
            if (vCase.getStatus() == VerificationCaseStatus.APPROVED || vCase.getStatus() == VerificationCaseStatus.REJECTED) {
                tracker.setStatus(VerificationSlaStatus.COMPLETED);
                tracker.setActualCompletedAt(vCase.getCompletedAt() != null ? vCase.getCompletedAt() : now);
                trackerRepository.save(tracker);
                continue;
            }

            LocalDateTime deadline = tracker.getSlaDeadline();
            int reminderHours = tracker.getPolicy() != null ? tracker.getPolicy().getReminderThresholdHours() : 12;

            // 1. SLA BREACH / OVERDUE
            if (now.isAfter(deadline) || now.isEqual(deadline)) {
                long overdueMinutes = Duration.between(deadline, now).toMinutes();
                if (!tracker.isEscalated()) {
                    tracker.setEscalated(true);
                    tracker.setEscalatedAt(now);
                    tracker.setStatus(VerificationSlaStatus.OVERDUE);
                    tracker.setEscalationLevel(VerificationEscalationLevel.LEVEL_1);
                    trackerRepository.save(tracker);

                    vCase.setPriority("ESCALATED");
                    caseRepository.save(vCase);

                    // History
                    VerificationEscalationHistory history = VerificationEscalationHistory.builder()
                            .verificationCase(vCase)
                            .escalationLevel(VerificationEscalationLevel.LEVEL_1)
                            .triggerType(VerificationEscalationTriggerType.AUTOMATIC)
                            .actorEmail("system-sla-monitor@hyrrapp.com")
                            .reason("Automatic escalation: Verification review exceeded SLA deadline (" + deadline + ")")
                            .previousReviewerEmail(vCase.getAssignedReviewer() != null ? vCase.getAssignedReviewer().getEmail() : null)
                            .actionTaken("AUTOMATIC_SLA_BREACH_ALERT")
                            .build();
                    escalationHistoryRepository.save(history);

                    // Audit
                    VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                            .verificationCase(vCase)
                            .actorEmail("system-sla-monitor@hyrrapp.com")
                            .action("SLA_BREACH_DETECTED")
                            .stage(vCase.getCurrentStage().name())
                            .previousStatus("ON_TRACK")
                            .newStatus("OVERDUE")
                            .details("SLA deadline of " + deadline + " was breached. Escalation Level 1 applied.")
                            .build();
                    auditEventRepository.save(auditEvent);

                    // Notification
                    if (vCase.getAssignedReviewer() != null) {
                        notificationService.createNotification(CreateNotificationCommand.builder()
                                .userId(vCase.getAssignedReviewer().getId())
                                .type(NotificationType.VERIFICATION_SLA_BREACHED)
                                .title("Overdue: Verification SLA Breached")
                                .message("Case " + vCase.getCaseNumber() + " has exceeded its deadline. Urgent review required.")
                                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                                .relatedResourceId(vCase.getId())
                                .idempotencyKey("tenant:" + vCase.getCompany().getId() + ":sla-breach:case:" + vCase.getId() + ":stage:" + vCase.getCurrentStage())
                                .build());
                    }
                    verificationNotificationService.notifyCaseOverdue(vCase, deadline, overdueMinutes / 60);

                    evaluatedCount++;
                }
            }
            // 2. APPROACHING DEADLINE / REMINDER
            else if (!tracker.isReminderSent()) {
                long remainingMinutes = Duration.between(now, deadline).toMinutes();
                if (remainingMinutes <= reminderHours * 60L) {
                    tracker.setReminderSent(true);
                    tracker.setReminderSentAt(now);
                    tracker.setStatus(VerificationSlaStatus.APPROACHING_DEADLINE);
                    trackerRepository.save(tracker);

                    // Audit
                    VerificationAuditEvent auditEvent = VerificationAuditEvent.builder()
                            .verificationCase(vCase)
                            .actorEmail("system-sla-monitor@hyrrapp.com")
                            .action("SLA_REMINDER_SENT")
                            .stage(vCase.getCurrentStage().name())
                            .details("Deadline approaching in " + remainingMinutes / 60 + " hours. Reminder sent to reviewer.")
                            .build();
                    auditEventRepository.save(auditEvent);

                    // Notification to reviewer
                    if (vCase.getAssignedReviewer() != null) {
                        notificationService.createNotification(CreateNotificationCommand.builder()
                                .userId(vCase.getAssignedReviewer().getId())
                                .type(NotificationType.VERIFICATION_SLA_WARNING)
                                .title("Deadline Approaching: Verification Review")
                                .message("Case " + vCase.getCaseNumber() + " is approaching its SLA deadline (" + deadline + "). Please complete your review.")
                                .relatedResourceType(RelatedResourceType.VERIFICATION_CASE)
                                .relatedResourceId(vCase.getId())
                                .idempotencyKey("tenant:" + vCase.getCompany().getId() + ":sla-warning:case:" + vCase.getId() + ":stage:" + vCase.getCurrentStage())
                                .build());
                    }
                    verificationNotificationService.notifyDeadlineApproaching(vCase, deadline, remainingMinutes / 60);

                    evaluatedCount++;
                }
            }
        }

        return evaluatedCount;
    }

    private CaseSlaDetailResponse toDetailResponse(VerificationCaseSlaTracker t) {
        CompanyVerificationCase c = t.getVerificationCase();
        VerificationSlaPolicy p = t.getPolicy();
        LocalDateTime now = LocalDateTime.now();

        long remainingMins = slaCalculator.calculateRemainingMinutes(now, t.getSlaDeadline());
        long overdueMins = slaCalculator.calculateOverdueMinutes(now, t.getSlaDeadline());
        boolean isOverdue = overdueMins > 0;
        long elapsedMins = Duration.between(t.getSlaStartTime(), now).toMinutes();

        VerificationSlaStatus computedStatus = t.getStatus();
        if (t.getStatus() != VerificationSlaStatus.COMPLETED && !t.isPaused()) {
            computedStatus = slaCalculator.determineStatus(
                    now,
                    t.getSlaDeadline(),
                    p != null ? p.getReminderThresholdHours() : 12,
                    false,
                    false,
                    t.isEscalated()
            );
        }

        return CaseSlaDetailResponse.builder()
                .caseId(c.getId())
                .caseNumber(c.getCaseNumber())
                .companyId(c.getCompany() != null ? c.getCompany().getId() : null)
                .companyName(c.getCompany() != null ? c.getCompany().getName() : "Unknown")
                .priority(c.getPriority())
                .currentStage(c.getCurrentStage() != null ? c.getCurrentStage().name() : null)
                .caseStatus(c.getStatus() != null ? c.getStatus().name() : null)
                .policyKey(p != null ? p.getPolicyKey() : "STANDARD_DEFAULT")
                .policyName(p != null ? p.getName() : "Standard Verification")
                .targetDurationHours(p != null ? p.getTargetDurationHours() : 48)
                .durationType(p != null && p.getDurationType() != null ? p.getDurationType().name() : "CALENDAR_HOURS")
                .slaStartTime(t.getSlaStartTime())
                .slaDeadline(t.getSlaDeadline())
                .slaStatus(computedStatus)
                .escalationLevel(t.getEscalationLevel())
                .elapsedMinutes(elapsedMins)
                .remainingMinutes(remainingMins)
                .overdue(isOverdue)
                .overdueMinutes(overdueMins)
                .reminderSent(t.isReminderSent())
                .reminderSentAt(t.getReminderSentAt())
                .escalated(t.isEscalated())
                .escalatedAt(t.getEscalatedAt())
                .paused(t.isPaused())
                .pausedAt(t.getPausedAt())
                .totalPausedMinutes(t.getTotalPausedDurationMinutes())
                .actualCompletedAt(t.getActualCompletedAt())
                .assignedReviewerEmail(c.getAssignedReviewer() != null ? c.getAssignedReviewer().getEmail() : null)
                .assignedReviewerName(c.getAssignedReviewer() != null ? c.getAssignedReviewer().getName() : null)
                .build();
    }
}
