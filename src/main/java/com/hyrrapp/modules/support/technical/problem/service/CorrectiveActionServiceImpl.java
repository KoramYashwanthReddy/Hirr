package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.CorrectiveActionRequest;
import com.hyrrapp.modules.support.technical.problem.dto.CorrectiveActionResponse;
import com.hyrrapp.modules.support.technical.problem.dto.UpdateCorrectiveActionRequest;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCorrectiveActionEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemCorrectiveActionRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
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
public class CorrectiveActionServiceImpl implements CorrectiveActionService {

    private final SupportProblemRepository problemRepository;
    private final SupportProblemCorrectiveActionRepository correctiveActionRepository;
    private final ProblemManagementService problemManagementService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public List<CorrectiveActionResponse> listActions(Long problemId) {
        return correctiveActionRepository.findByProblemIdOrderByCreatedAtDesc(problemId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public CorrectiveActionResponse createAction(Long problemId, CorrectiveActionRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        int nextOrder = (int) correctiveActionRepository.countByProblemId(problemId) + 1;
        String ref = "ACT-" + problem.getProblemReference() + "-" + String.format("%02d", nextOrder);

        String ownerId = request.getOwnerId() != null ? request.getOwnerId() :
                (principal != null ? String.valueOf(principal.getId()) : "SYSTEM");
        String ownerName = request.getOwnerName() != null ? request.getOwnerName() :
                (principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Engineer");

        SupportProblemCorrectiveActionEntity entity = SupportProblemCorrectiveActionEntity.builder()
                .actionReference(ref)
                .problemId(problemId)
                .title(secretSanitizer.sanitize(request.getTitle()))
                .description(secretSanitizer.sanitize(request.getDescription()))
                .category(request.getCategory() != null ? request.getCategory() : "CODE_CHANGE")
                .ownerId(ownerId)
                .ownerName(ownerName)
                .responsibleTeam(request.getResponsibleTeam())
                .priority(request.getPriority() != null ? request.getPriority() : "HIGH")
                .status("PROPOSED")
                .targetDate(request.getTargetDate())
                .relatedHandoffId(request.getRelatedHandoffId())
                .blockers(secretSanitizer.sanitize(request.getBlockers()))
                .build();

        SupportProblemCorrectiveActionEntity saved = correctiveActionRepository.save(entity);

        problemManagementService.logEvent(problemId, "CORRECTIVE_ACTION_CREATED", null, "PROPOSED",
                "Created corrective action " + ref + ": " + saved.getTitle(), principal);

        return toResponse(saved);
    }

    @Override
    @Transactional
    public CorrectiveActionResponse updateAction(Long problemId, String actionReference, UpdateCorrectiveActionRequest request, UserPrincipal principal) {
        SupportProblemCorrectiveActionEntity entity = correctiveActionRepository.findByActionReference(actionReference)
                .orElseThrow(() -> new IllegalArgumentException("Corrective action not found with reference: " + actionReference));

        if (!entity.getProblemId().equals(problemId)) {
            throw new IllegalArgumentException("Action does not belong to problem id: " + problemId);
        }

        String oldStatus = entity.getStatus();
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus());
            if ("COMPLETED".equalsIgnoreCase(request.getStatus())) {
                entity.setCompletedAt(LocalDateTime.now());
            }
        }
        if (request.getPriority() != null) {
            entity.setPriority(request.getPriority());
        }
        if (request.getTargetDate() != null) {
            entity.setTargetDate(request.getTargetDate());
        }
        if (request.getBlockers() != null) {
            entity.setBlockers(secretSanitizer.sanitize(request.getBlockers()));
        }
        if (request.getCompletionNotes() != null) {
            entity.setCompletionNotes(secretSanitizer.sanitize(request.getCompletionNotes()));
        }

        SupportProblemCorrectiveActionEntity saved = correctiveActionRepository.save(entity);

        // Update problem lifecycle status if appropriate
        if ("IN_PROGRESS".equalsIgnoreCase(request.getStatus())) {
            SupportProblemEntity problem = problemRepository.findById(problemId).orElse(null);
            if (problem != null && !"CLOSED".equals(problem.getStatus()) && !"RESOLVED".equals(problem.getStatus())) {
                problem.setStatus("CORRECTIVE_ACTION_IN_PROGRESS");
                problemRepository.save(problem);
            }
        }

        problemManagementService.logEvent(problemId, "CORRECTIVE_ACTION_UPDATED", oldStatus, saved.getStatus(),
                "Updated corrective action " + actionReference + " (status: " + saved.getStatus() + ")", principal);

        return toResponse(saved);
    }

    private CorrectiveActionResponse toResponse(SupportProblemCorrectiveActionEntity entity) {
        return CorrectiveActionResponse.builder()
                .actionId(entity.getActionId())
                .actionReference(entity.getActionReference())
                .problemId(entity.getProblemId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .ownerId(entity.getOwnerId())
                .ownerName(entity.getOwnerName())
                .responsibleTeam(entity.getResponsibleTeam())
                .priority(entity.getPriority())
                .status(entity.getStatus())
                .targetDate(entity.getTargetDate())
                .relatedHandoffId(entity.getRelatedHandoffId())
                .blockers(entity.getBlockers())
                .completionNotes(entity.getCompletionNotes())
                .completedAt(entity.getCompletedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
