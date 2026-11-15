package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.UpdateWorkaroundStatusRequest;
import com.hyrrapp.modules.support.technical.problem.dto.WorkaroundRequest;
import com.hyrrapp.modules.support.technical.problem.dto.WorkaroundResponse;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemWorkaroundEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemWorkaroundRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkaroundServiceImpl implements WorkaroundService {

    private final SupportProblemRepository problemRepository;
    private final SupportProblemWorkaroundRepository workaroundRepository;
    private final ProblemManagementService problemManagementService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public List<WorkaroundResponse> listWorkarounds(Long problemId) {
        return workaroundRepository.findByProblemIdOrderByCreatedAtDesc(problemId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public WorkaroundResponse proposeWorkaround(Long problemId, WorkaroundRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        int nextOrder = (int) workaroundRepository.countByProblemId(problemId) + 1;
        String ref = "WRK-" + problem.getProblemReference() + "-" + String.format("%02d", nextOrder);

        String creatorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String creatorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Engineer";

        SupportProblemWorkaroundEntity entity = SupportProblemWorkaroundEntity.builder()
                .workaroundReference(ref)
                .problemId(problemId)
                .title(secretSanitizer.sanitize(request.getTitle()))
                .description(secretSanitizer.sanitize(request.getDescription()))
                .applicabilityConditions(secretSanitizer.sanitize(request.getApplicabilityConditions()))
                .implementationInstructions(secretSanitizer.sanitize(request.getImplementationInstructions()))
                .knownLimitations(secretSanitizer.sanitize(request.getKnownLimitations()))
                .safetyConsiderations(secretSanitizer.sanitize(request.getSafetyConsiderations()))
                .status("DRAFT")
                .createdById(creatorId)
                .createdByName(creatorName)
                .build();

        SupportProblemWorkaroundEntity saved = workaroundRepository.save(entity);

        problemManagementService.logEvent(problemId, "WORKAROUND_PROPOSED", null, "DRAFT",
                "Proposed workaround " + ref + ": " + saved.getTitle(), principal);

        return toResponse(saved);
    }

    @Override
    @Transactional
    public WorkaroundResponse updateWorkaroundStatus(Long problemId, String workaroundReference, UpdateWorkaroundStatusRequest request, UserPrincipal principal) {
        SupportProblemWorkaroundEntity entity = workaroundRepository.findByWorkaroundReference(workaroundReference)
                .orElseThrow(() -> new IllegalArgumentException("Workaround not found with reference: " + workaroundReference));

        if (!entity.getProblemId().equals(problemId)) {
            throw new IllegalArgumentException("Workaround does not belong to problem id: " + problemId);
        }

        String oldStatus = entity.getStatus();
        String newStatus = request.getStatus();
        entity.setStatus(newStatus);

        if ("APPROVED".equalsIgnoreCase(newStatus) || "ACTIVE".equalsIgnoreCase(newStatus)) {
            String reviewerId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
            String reviewerName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Reviewer";
            entity.setReviewedById(reviewerId);
            entity.setReviewedByName(reviewerName);
            entity.setReviewedAt(LocalDateTime.now());
        }

        SupportProblemWorkaroundEntity saved = workaroundRepository.save(entity);

        // If an active workaround is available, elevate problem state if applicable
        if ("ACTIVE".equalsIgnoreCase(newStatus)) {
            SupportProblemEntity problem = problemRepository.findById(problemId).orElse(null);
            if (problem != null && ("IDENTIFIED".equals(problem.getStatus()) || "UNDER_ASSESSMENT".equals(problem.getStatus())
                    || "INVESTIGATION_IN_PROGRESS".equals(problem.getStatus()) || "ROOT_CAUSE_SUSPECTED".equals(problem.getStatus()))) {
                problem.setStatus("WORKAROUND_AVAILABLE");
                problemRepository.save(problem);
            }
        }

        problemManagementService.logEvent(problemId, "WORKAROUND_STATUS_CHANGED", oldStatus, newStatus,
                "Workaround " + workaroundReference + " status changed to " + newStatus, principal);

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkaroundResponse> getActiveWorkarounds(Long problemId) {
        return workaroundRepository.findByProblemIdAndStatus(problemId, "ACTIVE").stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    private WorkaroundResponse toResponse(SupportProblemWorkaroundEntity entity) {
        return WorkaroundResponse.builder()
                .workaroundId(entity.getWorkaroundId())
                .workaroundReference(entity.getWorkaroundReference())
                .problemId(entity.getProblemId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .applicabilityConditions(entity.getApplicabilityConditions())
                .implementationInstructions(entity.getImplementationInstructions())
                .knownLimitations(entity.getKnownLimitations())
                .safetyConsiderations(entity.getSafetyConsiderations())
                .status(entity.getStatus())
                .createdById(entity.getCreatedById())
                .createdByName(entity.getCreatedByName())
                .reviewedById(entity.getReviewedById())
                .reviewedByName(entity.getReviewedByName())
                .reviewedAt(entity.getReviewedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
