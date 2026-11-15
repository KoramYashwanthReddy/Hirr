package com.hyrrapp.modules.support.technical.troubleshooting.service;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.dto.*;
import com.hyrrapp.modules.support.technical.troubleshooting.entity.*;
import com.hyrrapp.modules.support.technical.troubleshooting.repository.*;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class DiagnosticTroubleshootingServiceImpl implements DiagnosticTroubleshootingService {

    private final SupportDiagnosticErrorObservationRepository errorRepo;
    private final SupportTroubleshootingPlaybookRepository playbookRepo;
    private final SupportTroubleshootingPlaybookStepRepository playbookStepRepo;
    private final SupportTroubleshootingAttemptRepository attemptRepo;
    private final SupportTroubleshootingStepResultRepository stepResultRepo;
    private final SupportDiagnosticCaseRepository caseRepo;
    private final SupportDiagnosticCaseActivityRepository caseActivityRepo;
    private final DiagnosticSecretSanitizer sanitizer;

    private static final Set<String> ALLOWED_FINAL_OUTCOMES = Set.of(
            "CONFIRMED", "NOT_REPRODUCED", "INCONCLUSIVE",
            "INFORMATION_REQUIRED", "ESCALATION_REQUIRED",
            "RESOLVED_BY_CONFIGURATION", "RESOLVED_BY_USER_ACTION",
            "RESOLVED_BY_EXISTING_PROCEDURE"
    );

    private static final Set<String> ALLOWED_STEP_OUTCOMES = Set.of(
            "PASS", "FAIL", "NOT_APPLICABLE", "INCONCLUSIVE", "BLOCKED"
    );

    @Override
    @Transactional
    public DiagnosticErrorObservationDto recordErrorObservation(CreateErrorObservationRequest request, String createdBy) {
        log.info("Recording diagnostic error observation category={}, component={}", request.getCategory(), request.getServiceComponent());

        String errorId = "ERR-OBS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String correlationId = request.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "corr-" + UUID.randomUUID().toString().substring(0, 12);
        }

        String sanitizedSummary = sanitizer.sanitize(request.getErrorSummary());
        String sanitizedDetails = sanitizer.sanitize(request.getRawDetails());

        String status = "UNRESOLVED";
        if (request.getCaseId() != null && !request.getCaseId().isBlank()) {
            caseRepo.findByCaseId(request.getCaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Diagnostic case not found with ID: " + request.getCaseId()));
            status = "ASSOCIATED";
        }

        SupportDiagnosticErrorObservationEntity entity = SupportDiagnosticErrorObservationEntity.builder()
                .errorId(errorId)
                .caseId(request.getCaseId())
                .category(request.getCategory())
                .httpStatus(request.getHttpStatus())
                .httpMethod(request.getHttpMethod() != null ? request.getHttpMethod().toUpperCase() : null)
                .endpointTemplate(request.getEndpointTemplate())
                .correlationId(correlationId)
                .serviceComponent(request.getServiceComponent())
                .errorSummary(sanitizedSummary)
                .sanitizedDetails(sanitizedDetails)
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "PRODUCTION")
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "MEDIUM")
                .status(status)
                .occurrenceCount(1)
                .firstSeenAt(LocalDateTime.now())
                .lastSeenAt(LocalDateTime.now())
                .createdBy(createdBy != null ? createdBy : "SYSTEM")
                .build();

        SupportDiagnosticErrorObservationEntity saved = errorRepo.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DiagnosticErrorObservationDto> searchErrors(String category, String status, String serviceComponent,
                                                            String caseId, Integer httpStatus, String query, Pageable pageable) {
        return errorRepo.searchErrors(category, status, serviceComponent, caseId, httpStatus, query, pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public DiagnosticErrorObservationDto getErrorObservation(String errorId) {
        SupportDiagnosticErrorObservationEntity entity = errorRepo.findByErrorId(errorId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic error observation not found: " + errorId));
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public DiagnosticErrorObservationDto associateErrorWithCase(String errorId, String caseId, String actorId, String actorName, String actorRole) {
        SupportDiagnosticErrorObservationEntity entity = errorRepo.findByErrorId(errorId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic error observation not found: " + errorId));

        SupportDiagnosticCaseEntity caseEntity = caseRepo.findByCaseId(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic case not found with ID: " + caseId));

        String oldCaseId = entity.getCaseId();
        entity.setCaseId(caseEntity.getCaseId());
        entity.setStatus("ASSOCIATED");
        SupportDiagnosticErrorObservationEntity saved = errorRepo.save(entity);

        // Record activity in diagnostic case history
        caseActivityRepo.save(SupportDiagnosticCaseActivityEntity.builder()
                .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .caseId(caseEntity.getCaseId())
                .activityType("ERROR_ASSOCIATED")
                .actorId(actorId)
                .actorName(actorName)
                .actorRole(actorRole)
                .previousValue(oldCaseId)
                .newValue(entity.getErrorId())
                .details("Associated diagnostic error " + entity.getErrorId() + " (" + entity.getCategory() + " - " + entity.getErrorSummary() + ")")
                .build());

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DiagnosticErrorObservationDto> listErrorsForCase(String caseId) {
        return errorRepo.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TroubleshootingPlaybookDto> listActivePlaybooks(String category) {
        List<SupportTroubleshootingPlaybookEntity> playbooks;
        if (category != null && !category.isBlank()) {
            playbooks = playbookRepo.findByCategoryAndIsActiveTrue(category);
        } else {
            playbooks = playbookRepo.findByIsActiveTrueOrderByCategoryAscTitleAsc();
        }

        return playbooks.stream()
                .map(this::mapPlaybookToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingPlaybookDto getPlaybook(String playbookId) {
        SupportTroubleshootingPlaybookEntity playbook = playbookRepo.findByPlaybookId(playbookId)
                .orElseThrow(() -> new ResourceNotFoundException("Troubleshooting playbook not found: " + playbookId));
        return mapPlaybookToDto(playbook);
    }

    @Override
    @Transactional
    public TroubleshootingAttemptDto startTroubleshootingAttempt(StartTroubleshootingAttemptRequest request, String engineerId, String engineerName) {
        SupportDiagnosticCaseEntity caseEntity = caseRepo.findByCaseId(request.getCaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Diagnostic case not found with ID: " + request.getCaseId()));

        SupportTroubleshootingPlaybookEntity playbook = playbookRepo.findByPlaybookIdAndIsActiveTrue(request.getPlaybookId())
                .orElseThrow(() -> new ResourceNotFoundException("Active troubleshooting playbook not found: " + request.getPlaybookId()));

        // Idempotency check: Cannot start another attempt if one is already active for this case and playbook
        if (attemptRepo.existsByCaseIdAndPlaybookIdAndStatus(caseEntity.getCaseId(), playbook.getPlaybookId(), "IN_PROGRESS")) {
            throw new IllegalStateException("An active troubleshooting attempt is already in progress for case " +
                    caseEntity.getCaseId() + " and playbook " + playbook.getPlaybookId());
        }

        String attemptId = "ATTEMPT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        SupportTroubleshootingAttemptEntity attempt = SupportTroubleshootingAttemptEntity.builder()
                .attemptId(attemptId)
                .caseId(caseEntity.getCaseId())
                .playbookId(playbook.getPlaybookId())
                .playbookVersion(playbook.getVersion())
                .category(playbook.getCategory())
                .status("IN_PROGRESS")
                .initiatingEngineerId(engineerId)
                .initiatingEngineerName(engineerName)
                .startedAt(LocalDateTime.now())
                .build();

        SupportTroubleshootingAttemptEntity saved = attemptRepo.save(attempt);

        // Record activity in case
        caseActivityRepo.save(SupportDiagnosticCaseActivityEntity.builder()
                .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .caseId(caseEntity.getCaseId())
                .activityType("TROUBLESHOOTING_ATTEMPT_STARTED")
                .actorId(engineerId)
                .actorName(engineerName)
                .actorRole("TECHNICAL_ENGINEER")
                .newValue(attemptId)
                .details("Started troubleshooting attempt " + attemptId + " using playbook " + playbook.getTitle())
                .build());

        return mapAttemptToDto(saved);
    }

    @Override
    @Transactional
    public TroubleshootingStepResultDto recordStepResult(String attemptId, RecordStepResultRequest request, String engineerId) {
        SupportTroubleshootingAttemptEntity attempt = attemptRepo.findByAttemptId(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Troubleshooting attempt not found: " + attemptId));

        if (!"IN_PROGRESS".equalsIgnoreCase(attempt.getStatus())) {
            throw new IllegalStateException("Cannot record step result for attempt in status: " + attempt.getStatus());
        }

        SupportTroubleshootingPlaybookStepEntity step = playbookStepRepo.findByPlaybookIdAndStepId(attempt.getPlaybookId(), request.getStepId())
                .orElseThrow(() -> new ResourceNotFoundException("Playbook step " + request.getStepId() + " not found for playbook " + attempt.getPlaybookId()));

        String outcome = request.getOutcome().toUpperCase();
        if (!ALLOWED_STEP_OUTCOMES.contains(outcome)) {
            throw new IllegalArgumentException("Invalid step outcome: " + request.getOutcome() + ". Allowed: " + ALLOWED_STEP_OUTCOMES);
        }

        String sanitizedNotes = sanitizer.sanitize(request.getEngineerNotes());

        SupportTroubleshootingStepResultEntity resultEntity = stepResultRepo.findByAttemptIdAndStepId(attemptId, step.getStepId())
                .orElseGet(() -> SupportTroubleshootingStepResultEntity.builder()
                        .resultId("RES-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                        .attemptId(attemptId)
                        .stepId(step.getStepId())
                        .stepOrder(step.getStepOrder())
                        .recordedBy(engineerId)
                        .build());

        resultEntity.setOutcome(outcome);
        resultEntity.setEngineerNotes(sanitizedNotes);
        resultEntity.setRecordedBy(engineerId);

        SupportTroubleshootingStepResultEntity saved = stepResultRepo.save(resultEntity);
        return mapStepResultToDto(saved);
    }

    @Override
    @Transactional
    public TroubleshootingAttemptDto completeTroubleshootingAttempt(String attemptId, CompleteTroubleshootingAttemptRequest request,
                                                                     String engineerId, String engineerName, String actorRole) {
        SupportTroubleshootingAttemptEntity attempt = attemptRepo.findByAttemptId(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Troubleshooting attempt not found: " + attemptId));

        if (!"IN_PROGRESS".equalsIgnoreCase(attempt.getStatus())) {
            throw new IllegalStateException("Cannot complete attempt in status: " + attempt.getStatus());
        }

        String outcome = request.getFinalOutcome().toUpperCase();
        if (!ALLOWED_FINAL_OUTCOMES.contains(outcome)) {
            throw new IllegalArgumentException("Invalid final outcome: " + request.getFinalOutcome() + ". Allowed: " + ALLOWED_FINAL_OUTCOMES);
        }

        String sanitizedNotes = sanitizer.sanitize(request.getOutcomeNotes());

        attempt.setStatus("COMPLETED");
        attempt.setFinalOutcome(outcome);
        attempt.setOutcomeNotes(sanitizedNotes);
        attempt.setCompletedAt(LocalDateTime.now());
        SupportTroubleshootingAttemptEntity saved = attemptRepo.save(attempt);

        // If reproduction confirmed, update case reproduction status
        caseRepo.findByCaseId(attempt.getCaseId()).ifPresent(c -> {
            if ("CONFIRMED".equalsIgnoreCase(outcome)) {
                c.setReproductionStatus("REPRODUCED");
                caseRepo.save(c);
            }
            caseActivityRepo.save(SupportDiagnosticCaseActivityEntity.builder()
                    .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .caseId(c.getCaseId())
                    .activityType("TROUBLESHOOTING_ATTEMPT_COMPLETED")
                    .actorId(engineerId)
                    .actorName(engineerName)
                    .actorRole(actorRole)
                    .previousValue("IN_PROGRESS")
                    .newValue("COMPLETED (" + outcome + ")")
                    .details("Troubleshooting completed with outcome " + outcome + ". Notes: " + sanitizedNotes)
                    .build());
        });

        return mapAttemptToDto(saved);
    }

    @Override
    @Transactional
    public TroubleshootingAttemptDto cancelTroubleshootingAttempt(String attemptId, String reason,
                                                                   String engineerId, String engineerName, String actorRole) {
        SupportTroubleshootingAttemptEntity attempt = attemptRepo.findByAttemptId(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Troubleshooting attempt not found: " + attemptId));

        if (!"IN_PROGRESS".equalsIgnoreCase(attempt.getStatus())) {
            throw new IllegalStateException("Cannot cancel attempt in status: " + attempt.getStatus());
        }

        attempt.setStatus("CANCELLED");
        attempt.setOutcomeNotes(sanitizer.sanitize(reason));
        attempt.setCompletedAt(LocalDateTime.now());
        SupportTroubleshootingAttemptEntity saved = attemptRepo.save(attempt);

        caseActivityRepo.save(SupportDiagnosticCaseActivityEntity.builder()
                .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .caseId(attempt.getCaseId())
                .activityType("TROUBLESHOOTING_ATTEMPT_CANCELLED")
                .actorId(engineerId)
                .actorName(engineerName)
                .actorRole(actorRole)
                .previousValue("IN_PROGRESS")
                .newValue("CANCELLED")
                .details("Cancelled troubleshooting attempt " + attemptId + ". Reason: " + reason)
                .build());

        return mapAttemptToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingAttemptDto getTroubleshootingAttempt(String attemptId) {
        SupportTroubleshootingAttemptEntity attempt = attemptRepo.findByAttemptId(attemptId)
                .orElseThrow(() -> new ResourceNotFoundException("Troubleshooting attempt not found: " + attemptId));
        return mapAttemptToDto(attempt);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TroubleshootingAttemptDto> listAttemptsForCase(String caseId) {
        return attemptRepo.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(this::mapAttemptToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingSummaryDto getTroubleshootingSummary() {
        long totalErrors = errorRepo.count();
        long unresolvedErrors = errorRepo.countByStatus("UNRESOLVED");
        long associatedErrors = errorRepo.countByStatus("ASSOCIATED");

        long totalAttempts = attemptRepo.count();
        long activeAttempts = attemptRepo.countByStatus("IN_PROGRESS");
        long completedAttempts = attemptRepo.countByStatus("COMPLETED");

        Map<String, Long> errorsByCategory = new HashMap<>();
        List.of("APPLICATION_EXCEPTION", "API_REQUEST_FAILURE", "AUTHENTICATION_FAILURE",
                "AUTHORIZATION_FAILURE", "INTEGRATION_FAILURE", "DATABASE_OPERATION_FAILURE",
                "REQUEST_VALIDATION_FAILURE").forEach(cat -> errorsByCategory.put(cat, errorRepo.countByCategory(cat)));

        Map<String, Long> attemptsByOutcome = new HashMap<>();
        ALLOWED_FINAL_OUTCOMES.forEach(outcome -> attemptsByOutcome.put(outcome, attemptRepo.countByFinalOutcome(outcome)));

        return TroubleshootingSummaryDto.builder()
                .totalErrors(totalErrors)
                .unresolvedErrors(unresolvedErrors)
                .associatedErrors(associatedErrors)
                .totalAttempts(totalAttempts)
                .activeAttempts(activeAttempts)
                .completedAttempts(completedAttempts)
                .errorsByCategory(errorsByCategory)
                .attemptsByOutcome(attemptsByOutcome)
                .build();
    }

    // =========================================================================
    // Mapping Helpers
    // =========================================================================

    private DiagnosticErrorObservationDto mapToDto(SupportDiagnosticErrorObservationEntity entity) {
        return DiagnosticErrorObservationDto.builder()
                .errorId(entity.getErrorId())
                .caseId(entity.getCaseId())
                .category(entity.getCategory())
                .httpStatus(entity.getHttpStatus())
                .httpMethod(entity.getHttpMethod())
                .endpointTemplate(entity.getEndpointTemplate())
                .correlationId(entity.getCorrelationId())
                .serviceComponent(entity.getServiceComponent())
                .errorSummary(entity.getErrorSummary())
                .sanitizedDetails(entity.getSanitizedDetails())
                .environment(entity.getEnvironment())
                .severity(entity.getSeverity())
                .status(entity.getStatus())
                .occurrenceCount(entity.getOccurrenceCount())
                .firstSeenAt(entity.getFirstSeenAt())
                .lastSeenAt(entity.getLastSeenAt())
                .createdBy(entity.getCreatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private TroubleshootingPlaybookDto mapPlaybookToDto(SupportTroubleshootingPlaybookEntity entity) {
        List<TroubleshootingPlaybookStepDto> steps = playbookStepRepo.findByPlaybookIdOrderByStepOrderAsc(entity.getPlaybookId()).stream()
                .map(this::mapStepToDto)
                .collect(Collectors.toList());

        return TroubleshootingPlaybookDto.builder()
                .playbookId(entity.getPlaybookId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .applicableStatus(entity.getApplicableStatus())
                .version(entity.getVersion())
                .isActive(entity.getIsActive())
                .steps(steps)
                .build();
    }

    private TroubleshootingPlaybookStepDto mapStepToDto(SupportTroubleshootingPlaybookStepEntity step) {
        return TroubleshootingPlaybookStepDto.builder()
                .stepId(step.getStepId())
                .playbookId(step.getPlaybookId())
                .stepOrder(step.getStepOrder())
                .title(step.getTitle())
                .instruction(step.getInstruction())
                .expectedObservation(step.getExpectedObservation())
                .verificationType(step.getVerificationType())
                .build();
    }

    private TroubleshootingAttemptDto mapAttemptToDto(SupportTroubleshootingAttemptEntity entity) {
        List<TroubleshootingStepResultDto> results = stepResultRepo.findByAttemptIdOrderByStepOrderAsc(entity.getAttemptId()).stream()
                .map(this::mapStepResultToDto)
                .collect(Collectors.toList());

        TroubleshootingPlaybookDto playbookDto = playbookRepo.findByPlaybookId(entity.getPlaybookId())
                .map(this::mapPlaybookToDto)
                .orElse(null);

        return TroubleshootingAttemptDto.builder()
                .attemptId(entity.getAttemptId())
                .caseId(entity.getCaseId())
                .playbookId(entity.getPlaybookId())
                .playbookVersion(entity.getPlaybookVersion())
                .category(entity.getCategory())
                .status(entity.getStatus())
                .finalOutcome(entity.getFinalOutcome())
                .outcomeNotes(entity.getOutcomeNotes())
                .initiatingEngineerId(entity.getInitiatingEngineerId())
                .initiatingEngineerName(entity.getInitiatingEngineerName())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .stepResults(results)
                .playbook(playbookDto)
                .build();
    }

    private TroubleshootingStepResultDto mapStepResultToDto(SupportTroubleshootingStepResultEntity entity) {
        return TroubleshootingStepResultDto.builder()
                .resultId(entity.getResultId())
                .attemptId(entity.getAttemptId())
                .stepId(entity.getStepId())
                .stepOrder(entity.getStepOrder())
                .outcome(entity.getOutcome())
                .engineerNotes(entity.getEngineerNotes())
                .recordedBy(entity.getRecordedBy())
                .recordedAt(entity.getRecordedAt())
                .build();
    }
}

