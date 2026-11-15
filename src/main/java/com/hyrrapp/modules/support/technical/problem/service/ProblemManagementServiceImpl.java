package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCaseAssociationEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEventEntity;
import com.hyrrapp.modules.support.technical.problem.repository.*;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemManagementServiceImpl implements ProblemManagementService {

    private final SupportProblemRepository problemRepository;
    private final SupportProblemCaseAssociationRepository caseAssociationRepository;
    private final SupportProblemHypothesisRepository hypothesisRepository;
    private final SupportProblemWorkaroundRepository workaroundRepository;
    private final SupportProblemCorrectiveActionRepository correctiveActionRepository;
    private final SupportProblemEventRepository eventRepository;
    private final SupportProblemDetectionCandidateRepository detectionCandidateRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public ProblemResponse createProblem(CreateProblemRequest request, UserPrincipal principal) {
        String reference = generateProblemReference();
        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Automated Engine";

        SupportProblemEntity entity = SupportProblemEntity.builder()
                .problemReference(reference)
                .title(secretSanitizer.sanitize(request.getTitle()))
                .summary(secretSanitizer.sanitize(request.getSummary()))
                .description(secretSanitizer.sanitize(request.getDescription()))
                .category(request.getCategory() != null ? request.getCategory() : "API_FAILURE")
                .classification(request.getClassification() != null ? request.getClassification() : "RECURRING_INCIDENT")
                .severity(request.getSeverity() != null ? request.getSeverity() : "SEV2")
                .priority(request.getPriority() != null ? request.getPriority() : "HIGH")
                .status("IDENTIFIED")
                .detectionSource(request.getDetectionSource() != null ? request.getDetectionSource() : "MANUAL")
                .affectedComponent(secretSanitizer.sanitize(request.getAffectedComponent()))
                .affectedService(secretSanitizer.sanitize(request.getAffectedService()))
                .affectedEnvironment(request.getAffectedEnvironment() != null ? request.getAffectedEnvironment() : "PRODUCTION")
                .affectedVersion(secretSanitizer.sanitize(request.getAffectedVersion()))
                .assignedInvestigatorId(request.getAssignedInvestigatorId() != null ? request.getAssignedInvestigatorId() : actorId)
                .assignedInvestigatorName(request.getAssignedInvestigatorName() != null ? request.getAssignedInvestigatorName() : actorName)
                .owningTeamId(request.getOwningTeamId())
                .owningTeamName(request.getOwningTeamName())
                .suspectedRootCause(secretSanitizer.sanitize(request.getSuspectedRootCause()))
                .linkedCaseCount(0)
                .observedFailureCount(0)
                .build();

        SupportProblemEntity saved = problemRepository.save(entity);

        // If an initial case was provided, link it immediately
        if (request.getInitialCaseId() != null && !request.getInitialCaseId().isBlank()) {
            SupportProblemCaseAssociationEntity assoc = SupportProblemCaseAssociationEntity.builder()
                    .associationId("SPCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .problemId(saved.getProblemId())
                    .caseId(request.getInitialCaseId())
                    .caseReference(request.getInitialCaseId())
                    .caseTitle("Initial Correlated Case")
                    .relationshipType("SYMPTOM_OF")
                    .rationale("Initial correlated diagnostic case at problem identification.")
                    .associatedById(actorId)
                    .associatedByName(actorName)
                    .build();
            caseAssociationRepository.save(assoc);
            saved.setLinkedCaseCount(1);
            saved.setStatus("UNDER_ASSESSMENT");
            saved = problemRepository.save(saved);
        }

        logEvent(saved.getProblemId(), "PROBLEM_CREATED", null, saved.getStatus(),
                "Problem record created: " + saved.getTitle(), principal);

        return toProblemResponse(saved);
    }

    @Override
    @Transactional
    public ProblemResponse updateProblem(Long problemId, UpdateProblemRequest request, UserPrincipal principal) {
        SupportProblemEntity entity = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            entity.setTitle(secretSanitizer.sanitize(request.getTitle()));
        }
        if (request.getSummary() != null) {
            entity.setSummary(secretSanitizer.sanitize(request.getSummary()));
        }
        if (request.getDescription() != null && !request.getDescription().isBlank()) {
            entity.setDescription(secretSanitizer.sanitize(request.getDescription()));
        }
        if (request.getCategory() != null) {
            entity.setCategory(request.getCategory());
        }
        if (request.getClassification() != null) {
            entity.setClassification(request.getClassification());
        }
        if (request.getSeverity() != null) {
            entity.setSeverity(request.getSeverity());
        }
        if (request.getPriority() != null) {
            entity.setPriority(request.getPriority());
        }
        if (request.getAffectedComponent() != null) {
            entity.setAffectedComponent(secretSanitizer.sanitize(request.getAffectedComponent()));
        }
        if (request.getAffectedService() != null) {
            entity.setAffectedService(secretSanitizer.sanitize(request.getAffectedService()));
        }
        if (request.getAffectedEnvironment() != null) {
            entity.setAffectedEnvironment(request.getAffectedEnvironment());
        }
        if (request.getAffectedVersion() != null) {
            entity.setAffectedVersion(secretSanitizer.sanitize(request.getAffectedVersion()));
        }
        if (request.getAssignedInvestigatorId() != null) {
            entity.setAssignedInvestigatorId(request.getAssignedInvestigatorId());
        }
        if (request.getAssignedInvestigatorName() != null) {
            entity.setAssignedInvestigatorName(request.getAssignedInvestigatorName());
        }
        if (request.getOwningTeamId() != null) {
            entity.setOwningTeamId(request.getOwningTeamId());
        }
        if (request.getOwningTeamName() != null) {
            entity.setOwningTeamName(request.getOwningTeamName());
        }
        if (request.getSuspectedRootCause() != null) {
            entity.setSuspectedRootCause(secretSanitizer.sanitize(request.getSuspectedRootCause()));
        }
        if (request.getResolutionSummary() != null) {
            entity.setResolutionSummary(secretSanitizer.sanitize(request.getResolutionSummary()));
        }

        SupportProblemEntity updated = problemRepository.save(entity);
        logEvent(updated.getProblemId(), "PROBLEM_UPDATED", updated.getStatus(), updated.getStatus(),
                "Problem details updated.", principal);

        return toProblemResponse(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public ProblemResponse getProblemById(Long problemId) {
        SupportProblemEntity entity = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));
        return toProblemResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public ProblemResponse getProblemByReference(String reference) {
        SupportProblemEntity entity = problemRepository.findByProblemReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with reference: " + reference));
        return toProblemResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProblemResponse> listProblems(String status, String category, String severity, String search) {
        List<SupportProblemEntity> all = problemRepository.findAllByOrderByCreatedAtDesc();

        return all.stream()
                .filter(p -> status == null || status.isBlank() || p.getStatus().equalsIgnoreCase(status))
                .filter(p -> category == null || category.isBlank() || p.getCategory().equalsIgnoreCase(category))
                .filter(p -> severity == null || severity.isBlank() || p.getSeverity().equalsIgnoreCase(severity))
                .filter(p -> {
                    if (search == null || search.isBlank()) return true;
                    String q = search.toLowerCase(Locale.ROOT);
                    return p.getProblemReference().toLowerCase(Locale.ROOT).contains(q) ||
                            p.getTitle().toLowerCase(Locale.ROOT).contains(q) ||
                            (p.getSummary() != null && p.getSummary().toLowerCase(Locale.ROOT).contains(q)) ||
                            (p.getAffectedComponent() != null && p.getAffectedComponent().toLowerCase(Locale.ROOT).contains(q));
                })
                .map(this::toProblemResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ProblemResponse transitionStatus(Long problemId, TransitionProblemStatusRequest request, UserPrincipal principal) {
        SupportProblemEntity entity = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        String oldStatus = entity.getStatus();
        String newStatus = request.getStatus();

        entity.setStatus(newStatus);
        SupportProblemEntity saved = problemRepository.save(entity);

        String rationale = request.getRationale() != null ? request.getRationale() : "Status changed to " + newStatus;
        logEvent(saved.getProblemId(), "STATUS_TRANSITION", oldStatus, newStatus, rationale, principal);

        return toProblemResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ProblemStatsResponse getStats() {
        long total = problemRepository.count();
        long identified = problemRepository.countByStatus("IDENTIFIED");
        long underAssessment = problemRepository.countByStatus("UNDER_ASSESSMENT");
        long inProgress = problemRepository.countByStatus("INVESTIGATION_IN_PROGRESS");
        long rcaConfirmed = problemRepository.countByStatus("ROOT_CAUSE_CONFIRMED");
        long workaroundAvail = problemRepository.countByStatus("WORKAROUND_AVAILABLE");
        long resolved = problemRepository.countByStatus("RESOLVED");
        long closed = problemRepository.countByStatus("CLOSED");

        long sev1 = problemRepository.countBySeverity("SEV1");
        long sev2 = problemRepository.countBySeverity("SEV2");
        long sev3 = problemRepository.countBySeverity("SEV3");
        long sev4 = problemRepository.countBySeverity("SEV4");

        long totalCandidates = detectionCandidateRepository.count();
        long newCandidates = detectionCandidateRepository.countByStatus("NEW_CANDIDATE");
        long confirmedPattern = detectionCandidateRepository.countByStatus("CONFIRMED_PATTERN");

        return ProblemStatsResponse.builder()
                .totalProblems(total)
                .openProblems(identified + underAssessment + inProgress)
                .underAssessmentProblems(underAssessment)
                .rootCauseConfirmedProblems(rcaConfirmed)
                .workaroundAvailableProblems(workaroundAvail)
                .resolvedProblems(resolved)
                .closedProblems(closed)
                .sev1Count(sev1)
                .sev2Count(sev2)
                .sev3Count(sev3)
                .sev4Count(sev4)
                .totalDetectionCandidates(totalCandidates)
                .newDetectionCandidates(newCandidates)
                .confirmedPatternCandidates(confirmedPattern)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProblemEventResponse> getEvents(Long problemId) {
        return eventRepository.findByProblemIdOrderByCreatedAtDesc(problemId).stream()
                .map(e -> ProblemEventResponse.builder()
                        .eventId(e.getEventId())
                        .problemId(e.getProblemId())
                        .eventType(e.getEventType())
                        .actorId(e.getActorId())
                        .actorName(e.getActorName())
                        .previousState(e.getPreviousState())
                        .newState(e.getNewState())
                        .details(e.getDetails())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void logEvent(Long problemId, String eventType, String previousState, String newState, String details, UserPrincipal principal) {
        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Automated Engine";
        SupportProblemEventEntity event = SupportProblemEventEntity.builder()
                .problemId(problemId)
                .eventType(eventType)
                .previousState(previousState)
                .newState(newState)
                .actorId(actorId)
                .actorName(actorName)
                .details(secretSanitizer.sanitize(details))
                .build();
        eventRepository.save(event);
    }

    private String generateProblemReference() {
        long count = problemRepository.count() + 1;
        String candidate = String.format("PRB-%d-%04d", LocalDate.now().getYear(), count);
        while (problemRepository.findByProblemReference(candidate).isPresent()) {
            count++;
            candidate = String.format("PRB-%d-%04d", LocalDate.now().getYear(), count);
        }
        return candidate;
    }

    private ProblemResponse toProblemResponse(SupportProblemEntity entity) {
        long hypothesisCount = hypothesisRepository.countByProblemId(entity.getProblemId());
        long workaroundCount = workaroundRepository.countByProblemId(entity.getProblemId());
        long correctiveActionCount = correctiveActionRepository.countByProblemId(entity.getProblemId());

        return ProblemResponse.builder()
                .problemId(entity.getProblemId())
                .problemReference(entity.getProblemReference())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .classification(entity.getClassification())
                .severity(entity.getSeverity())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .detectionSource(entity.getDetectionSource())
                .affectedComponent(entity.getAffectedComponent())
                .affectedService(entity.getAffectedService())
                .affectedEnvironment(entity.getAffectedEnvironment())
                .affectedVersion(entity.getAffectedVersion())
                .assignedInvestigatorId(entity.getAssignedInvestigatorId())
                .assignedInvestigatorName(entity.getAssignedInvestigatorName())
                .owningTeamId(entity.getOwningTeamId())
                .owningTeamName(entity.getOwningTeamName())
                .suspectedRootCause(entity.getSuspectedRootCause())
                .confirmedRootCause(entity.getConfirmedRootCause())
                .confirmedAt(entity.getConfirmedAt())
                .confirmedBy(entity.getConfirmedBy())
                .resolutionSummary(entity.getResolutionSummary())
                .linkedCaseCount(entity.getLinkedCaseCount())
                .observedFailureCount(entity.getObservedFailureCount())
                .hypothesisCount(hypothesisCount)
                .workaroundCount(workaroundCount)
                .correctiveActionCount(correctiveActionCount)
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
