package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemDetectionCandidateEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemDetectionCandidateRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportDiagnosticErrorObservationEntity;
import com.hyrrapp.modules.support.technical.troubleshooting.repository.SupportDiagnosticErrorObservationRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecurringIssueDetectionServiceImpl implements RecurringIssueDetectionService {

    private final SupportProblemDetectionCandidateRepository candidateRepository;
    private final SupportProblemRepository problemRepository;
    private final ProblemManagementService problemManagementService;
    private final SupportDiagnosticErrorObservationRepository errorObservationRepository;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public List<DetectionCandidateResponse> listCandidates(String status) {
        List<SupportProblemDetectionCandidateEntity> list = candidateRepository.findAllByOrderByCreatedAtDesc();
        return list.stream()
                .filter(c -> status == null || status.isBlank() || c.getStatus().equalsIgnoreCase(status))
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public int evaluateObservations() {
        List<SupportDiagnosticErrorObservationEntity> observations = errorObservationRepository.findAll();
        int processedCount = 0;

        for (SupportDiagnosticErrorObservationEntity obs : observations) {
            String category = obs.getCategory() != null ? obs.getCategory().toUpperCase(Locale.ROOT) : "GENERAL";
            String component = obs.getServiceComponent() != null ? obs.getServiceComponent() : "unknown-service";
            String endpoint = obs.getEndpointTemplate() != null ? obs.getEndpointTemplate() : "/";
            Integer httpStatus = obs.getHttpStatus();

            String detectionKey = "KEY-" + category + "-" + component.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "-") +
                    "-" + endpoint.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9_-]", "-");

            Optional<SupportProblemDetectionCandidateEntity> existing = candidateRepository.findByDetectionKey(detectionKey);
            if (existing.isPresent()) {
                SupportProblemDetectionCandidateEntity candidate = existing.get();
                candidate.setOccurrenceCount(candidate.getOccurrenceCount() + 1);
                candidate.setLastObservedAt(LocalDateTime.now());
                if (candidate.getOccurrenceCount() >= 5 && "NEW_CANDIDATE".equals(candidate.getStatus())) {
                    candidate.setStatus("CONFIRMED_PATTERN");
                }
                candidateRepository.save(candidate);
            } else {
                String ref = "DET-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
                String signature = String.format("Recurring %s on %s %s (HTTP %s)", category, component, endpoint, httpStatus != null ? httpStatus : "N/A");

                SupportProblemDetectionCandidateEntity newCandidate = SupportProblemDetectionCandidateEntity.builder()
                        .detectionReference(ref)
                        .detectionSignature(signature)
                        .detectionKey(detectionKey)
                        .errorCategory(category)
                        .serviceComponent(component)
                        .endpointTemplate(endpoint)
                        .httpStatus(httpStatus)
                        .occurrenceCount(1)
                        .observationWindowHours(24)
                        .firstObservedAt(obs.getCreatedAt() != null ? obs.getCreatedAt() : LocalDateTime.now())
                        .lastObservedAt(LocalDateTime.now())
                        .status("NEW_CANDIDATE")
                        .build();
                candidateRepository.save(newCandidate);
            }
            processedCount++;
        }

        return processedCount;
    }

    @Override
    @Transactional
    public DetectionCandidateResponse reviewCandidate(Long candidateId, ReviewDetectionRequest request, UserPrincipal principal) {
        SupportProblemDetectionCandidateEntity candidate = candidateRepository.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Detection candidate not found with id: " + candidateId));

        String reviewer = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Reviewer";

        candidate.setStatus(request.getStatus());
        if (request.getReviewNotes() != null) {
            candidate.setReviewNotes(secretSanitizer.sanitize(request.getReviewNotes()));
        }
        if (request.getLinkToProblemId() != null) {
            SupportProblemEntity problem = problemRepository.findById(request.getLinkToProblemId())
                    .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + request.getLinkToProblemId()));
            candidate.setLinkedProblemId(problem.getProblemId());
            candidate.setStatus("LINKED_TO_PROBLEM");

            problem.setObservedFailureCount(problem.getObservedFailureCount() + candidate.getOccurrenceCount());
            problemRepository.save(problem);
        }
        candidate.setReviewedBy(reviewer);
        candidate.setReviewedAt(LocalDateTime.now());

        SupportProblemDetectionCandidateEntity saved = candidateRepository.save(candidate);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public ProblemResponse convertCandidateToProblem(Long candidateId, ConvertDetectionRequest request, UserPrincipal principal) {
        SupportProblemDetectionCandidateEntity candidate = candidateRepository.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Detection candidate not found with id: " + candidateId));

        String reviewer = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Reviewer";

        CreateProblemRequest problemReq = CreateProblemRequest.builder()
                .title(request.getTitle() != null ? request.getTitle() : candidate.getDetectionSignature())
                .summary(request.getSummary() != null ? request.getSummary() : "Automated recurring detection candidate conversion.")
                .description(request.getDescription() != null ? request.getDescription() : "Problem identified via recurring issue pattern: " + candidate.getDetectionSignature())
                .category(request.getCategory() != null ? request.getCategory() : candidate.getErrorCategory())
                .severity(request.getSeverity() != null ? request.getSeverity() : "SEV2")
                .priority(request.getPriority() != null ? request.getPriority() : "HIGH")
                .detectionSource("AUTOMATED_DETECTION")
                .affectedComponent(request.getAffectedComponent() != null ? request.getAffectedComponent() : candidate.getServiceComponent())
                .affectedService(request.getAffectedService() != null ? request.getAffectedService() : candidate.getServiceComponent())
                .assignedInvestigatorId(request.getAssignedInvestigatorId())
                .assignedInvestigatorName(request.getAssignedInvestigatorName())
                .build();

        ProblemResponse problemResp = problemManagementService.createProblem(problemReq, principal);

        candidate.setStatus("CONVERTED_TO_PROBLEM");
        candidate.setLinkedProblemId(problemResp.getProblemId());
        candidate.setReviewedBy(reviewer);
        candidate.setReviewedAt(LocalDateTime.now());
        candidate.setReviewNotes("Converted to problem " + problemResp.getProblemReference());
        candidateRepository.save(candidate);

        // Update problem observed failures
        SupportProblemEntity problemEntity = problemRepository.findById(problemResp.getProblemId()).orElse(null);
        if (problemEntity != null) {
            problemEntity.setObservedFailureCount(candidate.getOccurrenceCount());
            problemRepository.save(problemEntity);
            problemResp.setObservedFailureCount(candidate.getOccurrenceCount());
        }

        return problemResp;
    }

    private DetectionCandidateResponse toResponse(SupportProblemDetectionCandidateEntity entity) {
        return DetectionCandidateResponse.builder()
                .candidateId(entity.getCandidateId())
                .detectionReference(entity.getDetectionReference())
                .detectionSignature(entity.getDetectionSignature())
                .detectionKey(entity.getDetectionKey())
                .errorCategory(entity.getErrorCategory())
                .serviceComponent(entity.getServiceComponent())
                .endpointTemplate(entity.getEndpointTemplate())
                .httpStatus(entity.getHttpStatus())
                .occurrenceCount(entity.getOccurrenceCount())
                .observationWindowHours(entity.getObservationWindowHours())
                .firstObservedAt(entity.getFirstObservedAt())
                .lastObservedAt(entity.getLastObservedAt())
                .status(entity.getStatus())
                .reviewNotes(entity.getReviewNotes())
                .linkedProblemId(entity.getLinkedProblemId())
                .reviewedBy(entity.getReviewedBy())
                .reviewedAt(entity.getReviewedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
