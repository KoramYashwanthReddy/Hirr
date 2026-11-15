package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseActivityEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticCaseEntity;
import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticEvidenceEntity;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseActivityRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticCaseRepository;
import com.hyrrapp.modules.support.technical.repository.SupportDiagnosticEvidenceRepository;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionAttemptEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionReportEntity;
import com.hyrrapp.modules.support.technical.reproduction.entity.SupportBugReproductionStepEntity;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionAttemptRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionReportRepository;
import com.hyrrapp.modules.support.technical.reproduction.repository.SupportBugReproductionStepRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BugReproductionServiceImpl implements BugReproductionService {

    private final SupportBugReproductionReportRepository reportRepository;
    private final SupportBugReproductionStepRepository stepRepository;
    private final SupportBugReproductionAttemptRepository attemptRepository;
    private final SupportDiagnosticEvidenceRepository evidenceRepository;
    private final SupportDiagnosticCaseRepository caseRepository;
    private final SupportDiagnosticCaseActivityRepository activityRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public ReproductionReportDto createReproductionReport(CreateReproductionReportRequest request, UserPrincipal principal) {
        log.info("Creating reproduction report for case: {}", request.getCaseId());

        String sanitizedTitle = secretSanitizer.sanitize(request.getTitle());
        String sanitizedSummary = secretSanitizer.sanitize(request.getProblemSummary());
        String sanitizedPreconditions = secretSanitizer.sanitize(request.getPreconditions());

        String reportId = "REP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        String reporterId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String reporterName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        SupportBugReproductionReportEntity report = SupportBugReproductionReportEntity.builder()
                .reportId(reportId)
                .caseId(request.getCaseId())
                .title(sanitizedTitle)
                .problemSummary(sanitizedSummary)
                .preconditions(sanitizedPreconditions)
                .reproductionOutcome("NOT_ATTEMPTED")
                .frequency(request.getFrequency() != null ? request.getFrequency() : "ALWAYS")
                .severity(request.getSeverity() != null ? request.getSeverity() : "MEDIUM")
                .environment(request.getEnvironment() != null ? request.getEnvironment() : "PRODUCTION")
                .appVersion(request.getAppVersion())
                .suspectedComponent(request.getSuspectedComponent())
                .reporterId(reporterId)
                .reporterName(reporterName)
                .assignedInvestigatorId(request.getAssignedInvestigatorId() != null ? request.getAssignedInvestigatorId() : reporterId)
                .assignedInvestigatorName(request.getAssignedInvestigatorName() != null ? request.getAssignedInvestigatorName() : reporterName)
                .status("DRAFT")
                .attemptCount(0)
                .build();

        SupportBugReproductionReportEntity savedReport = reportRepository.save(report);

        if (request.getSteps() != null && !request.getSteps().isEmpty()) {
            int order = 1;
            for (CreateReproductionStepRequest stepReq : request.getSteps()) {
                SupportBugReproductionStepEntity stepEntity = SupportBugReproductionStepEntity.builder()
                        .stepId("RSTEP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                        .reportId(reportId)
                        .stepOrder(stepReq.getStepOrder() != null ? stepReq.getStepOrder() : order++)
                        .actionPerformed(secretSanitizer.sanitize(stepReq.getActionPerformed()))
                        .inputPrecondition(secretSanitizer.sanitize(stepReq.getInputPrecondition()))
                        .expectedBehavior(secretSanitizer.sanitize(stepReq.getExpectedBehavior()))
                        .observedBehavior(secretSanitizer.sanitize(stepReq.getObservedBehavior()))
                        .evidenceReferenceId(stepReq.getEvidenceReferenceId())
                        .notes(secretSanitizer.sanitize(stepReq.getNotes()))
                        .build();
                stepRepository.save(stepEntity);
            }
        }

        recordCaseActivity(request.getCaseId(), "REPRODUCTION_REPORT_CREATED", reporterId, reporterName,
                null, reportId, "Created bug reproduction report: " + sanitizedTitle);

        return mapToDto(savedReport);
    }

    @Override
    @Transactional(readOnly = true)
    public ReproductionReportDto getReproductionReportById(String reportId) {
        SupportBugReproductionReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reproduction report not found: " + reportId));
        return mapToDto(report);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReproductionReportDto> getReproductionReportsForCase(String caseId) {
        List<SupportBugReproductionReportEntity> list = reportRepository.findByCaseIdOrderByCreatedAtDesc(caseId);
        return list.stream().map(this::mapToDto).toList();
    }

    @Override
    @Transactional
    public ReproductionReportDto updateReproductionReport(String reportId, UpdateReproductionReportRequest request, UserPrincipal principal) {
        SupportBugReproductionReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reproduction report not found: " + reportId));

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            report.setTitle(secretSanitizer.sanitize(request.getTitle()));
        }
        if (request.getProblemSummary() != null && !request.getProblemSummary().isBlank()) {
            report.setProblemSummary(secretSanitizer.sanitize(request.getProblemSummary()));
        }
        if (request.getPreconditions() != null) {
            report.setPreconditions(secretSanitizer.sanitize(request.getPreconditions()));
        }
        if (request.getReproductionOutcome() != null) {
            report.setReproductionOutcome(request.getReproductionOutcome());
        }
        if (request.getFrequency() != null) {
            report.setFrequency(request.getFrequency());
        }
        if (request.getSeverity() != null) {
            report.setSeverity(request.getSeverity());
        }
        if (request.getEnvironment() != null) {
            report.setEnvironment(request.getEnvironment());
        }
        if (request.getAppVersion() != null) {
            report.setAppVersion(request.getAppVersion());
        }
        if (request.getSuspectedComponent() != null) {
            report.setSuspectedComponent(request.getSuspectedComponent());
        }
        if (request.getAssignedInvestigatorId() != null) {
            report.setAssignedInvestigatorId(request.getAssignedInvestigatorId());
        }
        if (request.getAssignedInvestigatorName() != null) {
            report.setAssignedInvestigatorName(request.getAssignedInvestigatorName());
        }
        if (request.getVerificationNotes() != null) {
            report.setVerificationNotes(secretSanitizer.sanitize(request.getVerificationNotes()));
        }
        if (request.getStatus() != null) {
            report.setStatus(request.getStatus());
        }

        SupportBugReproductionReportEntity saved = reportRepository.save(report);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ReproductionStepDto addReproductionStep(String reportId, CreateReproductionStepRequest request, UserPrincipal principal) {
        SupportBugReproductionReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reproduction report not found: " + reportId));

        int order = request.getStepOrder() != null ? request.getStepOrder() :
                (int) stepRepository.countByReportId(reportId) + 1;

        String stepId = "RSTEP-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        SupportBugReproductionStepEntity step = SupportBugReproductionStepEntity.builder()
                .stepId(stepId)
                .reportId(reportId)
                .stepOrder(order)
                .actionPerformed(secretSanitizer.sanitize(request.getActionPerformed()))
                .inputPrecondition(secretSanitizer.sanitize(request.getInputPrecondition()))
                .expectedBehavior(secretSanitizer.sanitize(request.getExpectedBehavior()))
                .observedBehavior(secretSanitizer.sanitize(request.getObservedBehavior()))
                .evidenceReferenceId(request.getEvidenceReferenceId())
                .notes(secretSanitizer.sanitize(request.getNotes()))
                .build();

        SupportBugReproductionStepEntity saved = stepRepository.save(step);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        recordCaseActivity(report.getCaseId(), "REPRODUCTION_STEP_ADDED", actorId, actorName,
                null, stepId, "Added reproduction step " + order + " to report: " + reportId);

        return mapStepToDto(saved);
    }

    @Override
    @Transactional
    public ReproductionAttemptDto recordReproductionAttempt(String reportId, RecordReproductionAttemptRequest request, UserPrincipal principal) {
        SupportBugReproductionReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reproduction report not found: " + reportId));

        String investigatorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String investigatorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        String attemptId = "ATTEMPT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        SupportBugReproductionAttemptEntity attempt = SupportBugReproductionAttemptEntity.builder()
                .attemptId(attemptId)
                .reportId(reportId)
                .investigatorId(investigatorId)
                .investigatorName(investigatorName)
                .environment(request.getEnvironment() != null ? request.getEnvironment() : report.getEnvironment())
                .appVersion(request.getAppVersion() != null ? request.getAppVersion() : report.getAppVersion())
                .outcome(request.getOutcome())
                .attemptNotes(secretSanitizer.sanitize(request.getAttemptNotes()))
                .blockers(secretSanitizer.sanitize(request.getBlockers()))
                .build();

        SupportBugReproductionAttemptEntity savedAttempt = attemptRepository.save(attempt);

        // Update report attempt count and outcome
        report.setAttemptCount(report.getAttemptCount() + 1);
        report.setReproductionOutcome(request.getOutcome());
        if ("REPRODUCED".equalsIgnoreCase(request.getOutcome())) {
            report.setStatus("VERIFIED");
        } else if ("CANNOT_REPRODUCE".equalsIgnoreCase(request.getOutcome())) {
            report.setStatus("INCONCLUSIVE");
        }
        reportRepository.save(report);

        // Update case reproduction status if case exists
        syncCaseReproductionStatus(report.getCaseId(), request.getOutcome());

        recordCaseActivity(report.getCaseId(), "REPRODUCTION_ATTEMPT_RECORDED", investigatorId, investigatorName,
                null, request.getOutcome(), "Recorded reproduction attempt: " + request.getOutcome());

        return mapAttemptToDto(savedAttempt);
    }

    @Override
    @Transactional
    public ReproductionReportDto evaluateOutcome(String reportId, String outcome, String verificationNotes, UserPrincipal principal) {
        SupportBugReproductionReportEntity report = reportRepository.findByReportId(reportId)
                .orElseThrow(() -> new IllegalArgumentException("Reproduction report not found: " + reportId));

        String prevOutcome = report.getReproductionOutcome();
        report.setReproductionOutcome(outcome);
        if (verificationNotes != null) {
            report.setVerificationNotes(secretSanitizer.sanitize(verificationNotes));
        }

        if ("REPRODUCED".equalsIgnoreCase(outcome)) {
            report.setStatus("VERIFIED");
        } else if ("CANNOT_REPRODUCE".equalsIgnoreCase(outcome)) {
            report.setStatus("INCONCLUSIVE");
        }

        SupportBugReproductionReportEntity saved = reportRepository.save(report);

        syncCaseReproductionStatus(report.getCaseId(), outcome);

        String actorId = principal != null && principal.getUsername() != null ? principal.getUsername() : "system";
        String actorName = principal != null && principal.getUsername() != null ? principal.getUsername() : "System User";

        recordCaseActivity(report.getCaseId(), "REPRODUCTION_OUTCOME_EVALUATED", actorId, actorName,
                prevOutcome, outcome, "Evaluated reproduction outcome to: " + outcome);

        return mapToDto(saved);
    }

    private void syncCaseReproductionStatus(String caseId, String outcome) {
        if (caseId == null || caseId.isBlank()) return;
        caseRepository.findByCaseId(caseId).ifPresent(c -> {
            c.setReproductionStatus(outcome);
            caseRepository.save(c);
        });
    }

    private void recordCaseActivity(String caseId, String type, String actorId, String actorName,
                                    String prevVal, String newVal, String details) {
        if (caseId == null || caseId.isBlank()) return;
        try {
            SupportDiagnosticCaseActivityEntity activity = SupportDiagnosticCaseActivityEntity.builder()
                    .activityId("ACT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .caseId(caseId)
                    .activityType(type)
                    .actorId(actorId)
                    .actorName(actorName)
                    .previousValue(prevVal)
                    .newValue(newVal)
                    .details(details)
                    .build();
            activityRepository.save(activity);
        } catch (Exception e) {
            log.warn("Failed to record case activity for case {}: {}", caseId, e.getMessage());
        }
    }

    private ReproductionReportDto mapToDto(SupportBugReproductionReportEntity entity) {
        List<ReproductionStepDto> steps = stepRepository.findByReportIdOrderByStepOrderAsc(entity.getReportId())
                .stream().map(this::mapStepToDto).toList();
        List<ReproductionAttemptDto> attempts = attemptRepository.findByReportIdOrderByAttemptedAtDesc(entity.getReportId())
                .stream().map(this::mapAttemptToDto).toList();
        List<EvidenceDetailDto> evidence = evidenceRepository.findByReportIdOrderByCreatedAtDesc(entity.getReportId())
                .stream().map(this::mapEvidenceToDto).toList();

        return ReproductionReportDto.builder()
                .reportId(entity.getReportId())
                .caseId(entity.getCaseId())
                .title(entity.getTitle())
                .problemSummary(entity.getProblemSummary())
                .preconditions(entity.getPreconditions())
                .reproductionOutcome(entity.getReproductionOutcome())
                .frequency(entity.getFrequency())
                .severity(entity.getSeverity())
                .environment(entity.getEnvironment())
                .appVersion(entity.getAppVersion())
                .suspectedComponent(entity.getSuspectedComponent())
                .reporterId(entity.getReporterId())
                .reporterName(entity.getReporterName())
                .assignedInvestigatorId(entity.getAssignedInvestigatorId())
                .assignedInvestigatorName(entity.getAssignedInvestigatorName())
                .verificationNotes(entity.getVerificationNotes())
                .status(entity.getStatus())
                .attemptCount(entity.getAttemptCount())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .steps(steps)
                .attempts(attempts)
                .evidenceList(evidence)
                .build();
    }

    private ReproductionStepDto mapStepToDto(SupportBugReproductionStepEntity s) {
        return ReproductionStepDto.builder()
                .stepId(s.getStepId())
                .reportId(s.getReportId())
                .stepOrder(s.getStepOrder())
                .actionPerformed(s.getActionPerformed())
                .inputPrecondition(s.getInputPrecondition())
                .expectedBehavior(s.getExpectedBehavior())
                .observedBehavior(s.getObservedBehavior())
                .evidenceReferenceId(s.getEvidenceReferenceId())
                .notes(s.getNotes())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private ReproductionAttemptDto mapAttemptToDto(SupportBugReproductionAttemptEntity a) {
        return ReproductionAttemptDto.builder()
                .attemptId(a.getAttemptId())
                .reportId(a.getReportId())
                .investigatorId(a.getInvestigatorId())
                .investigatorName(a.getInvestigatorName())
                .environment(a.getEnvironment())
                .appVersion(a.getAppVersion())
                .outcome(a.getOutcome())
                .attemptNotes(a.getAttemptNotes())
                .blockers(a.getBlockers())
                .attemptedAt(a.getAttemptedAt())
                .build();
    }

    private EvidenceDetailDto mapEvidenceToDto(SupportDiagnosticEvidenceEntity e) {
        return EvidenceDetailDto.builder()
                .evidenceId(e.getEvidenceId())
                .caseId(e.getCaseId())
                .reportId(e.getReportId())
                .evidenceType(e.getEvidenceType())
                .title(e.getTitle())
                .description(e.getDescription())
                .contentPayload(e.getContentPayload())
                .attachmentId(e.getAttachmentId())
                .fileName(e.getFileName())
                .fileSize(e.getFileSize())
                .mediaType(e.getMediaType())
                .checksum(e.getChecksum())
                .storagePath(e.getStoragePath())
                .visibility(e.getVisibility())
                .isSensitive(e.getIsSensitive())
                .sanitizationStatus(e.getSanitizationStatus())
                .verificationStatus(e.getVerificationStatus())
                .lifecycleStatus(e.getLifecycleStatus())
                .reviewedBy(e.getReviewedBy())
                .reviewedAt(e.getReviewedAt())
                .authorId(e.getAuthorId())
                .authorName(e.getAuthorName())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .version(e.getVersion())
                .build();
    }
}
