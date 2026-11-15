package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.*;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemFiveWhysEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemHypothesisEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemFiveWhysRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemHypothesisRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RootCauseAnalysisServiceImpl implements RootCauseAnalysisService {

    private final SupportProblemRepository problemRepository;
    private final SupportProblemHypothesisRepository hypothesisRepository;
    private final SupportProblemFiveWhysRepository fiveWhysRepository;
    private final ProblemManagementService problemManagementService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional(readOnly = true)
    public List<HypothesisResponse> listHypotheses(Long problemId) {
        return hypothesisRepository.findByProblemIdOrderByHypothesisOrderAsc(problemId).stream()
                .map(this::toHypothesisResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public HypothesisResponse addHypothesis(Long problemId, HypothesisRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        int nextOrder = (int) hypothesisRepository.countByProblemId(problemId) + 1;
        String ref = "HYP-" + problem.getProblemReference() + "-" + String.format("%02d", nextOrder);

        String investigatorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String investigatorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Investigator";

        SupportProblemHypothesisEntity entity = SupportProblemHypothesisEntity.builder()
                .hypothesisReference(ref)
                .problemId(problemId)
                .hypothesisOrder(nextOrder)
                .summary(secretSanitizer.sanitize(request.getSummary()))
                .detailedExplanation(secretSanitizer.sanitize(request.getDetailedExplanation()))
                .suspectedComponent(secretSanitizer.sanitize(request.getSuspectedComponent()))
                .proposedFailureMechanism(secretSanitizer.sanitize(request.getProposedFailureMechanism()))
                .supportingEvidence(secretSanitizer.sanitize(request.getSupportingEvidence()))
                .contradictingEvidence(secretSanitizer.sanitize(request.getContradictingEvidence()))
                .status("PROPOSED")
                .investigatorId(investigatorId)
                .investigatorName(investigatorName)
                .build();

        SupportProblemHypothesisEntity saved = hypothesisRepository.save(entity);

        problemManagementService.logEvent(problemId, "HYPOTHESIS_ADDED", null, null,
                "Added hypothesis " + ref + ": " + saved.getSummary(), principal);

        return toHypothesisResponse(saved);
    }

    @Override
    @Transactional
    public HypothesisResponse evaluateHypothesis(Long problemId, String hypothesisReference, EvaluateHypothesisRequest request, UserPrincipal principal) {
        SupportProblemHypothesisEntity entity = hypothesisRepository.findByHypothesisReference(hypothesisReference)
                .orElseThrow(() -> new IllegalArgumentException("Hypothesis not found with reference: " + hypothesisReference));

        if (!entity.getProblemId().equals(problemId)) {
            throw new IllegalArgumentException("Hypothesis does not belong to problem id: " + problemId);
        }

        String oldStatus = entity.getStatus();
        entity.setStatus(request.getStatus());
        if (request.getDecisionRationale() != null) {
            entity.setDecisionRationale(secretSanitizer.sanitize(request.getDecisionRationale()));
        }
        if ("CONFIRMED".equalsIgnoreCase(request.getStatus())) {
            entity.setConfirmedAt(LocalDateTime.now());
        }

        SupportProblemHypothesisEntity saved = hypothesisRepository.save(entity);

        problemManagementService.logEvent(problemId, "HYPOTHESIS_EVALUATED", oldStatus, saved.getStatus(),
                "Hypothesis " + hypothesisReference + " evaluated: " + saved.getStatus(), principal);

        return toHypothesisResponse(saved);
    }

    @Override
    @Transactional
    public ProblemResponse confirmRootCause(Long problemId, ConfirmRootCauseRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Investigator";

        problem.setConfirmedRootCause(secretSanitizer.sanitize(request.getConfirmedRootCause()));
        problem.setConfirmedAt(LocalDateTime.now());
        problem.setConfirmedBy(actorName);
        problem.setStatus("ROOT_CAUSE_CONFIRMED");

        if (request.getHypothesisReference() != null && !request.getHypothesisReference().isBlank()) {
            hypothesisRepository.findByHypothesisReference(request.getHypothesisReference()).ifPresent(h -> {
                h.setStatus("CONFIRMED");
                h.setConfirmedAt(LocalDateTime.now());
                if (request.getRationale() != null) {
                    h.setDecisionRationale(secretSanitizer.sanitize(request.getRationale()));
                }
                hypothesisRepository.save(h);
            });
        }

        SupportProblemEntity saved = problemRepository.save(problem);

        String rationale = request.getRationale() != null ? request.getRationale() : "Root cause confirmed.";
        problemManagementService.logEvent(problemId, "ROOT_CAUSE_CONFIRMED", null, "ROOT_CAUSE_CONFIRMED",
                rationale, principal);

        return problemManagementService.getProblemById(saved.getProblemId());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FiveWhysResponse> getFiveWhys(Long problemId) {
        return fiveWhysRepository.findByProblemIdOrderByWhyOrderAsc(problemId).stream()
                .map(this::toFiveWhysResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public List<FiveWhysResponse> saveFiveWhys(Long problemId, FiveWhysRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        // Replace existing Five Whys steps for this problem
        fiveWhysRepository.deleteByProblemId(problemId);

        List<SupportProblemFiveWhysEntity> created = new ArrayList<>();
        for (FiveWhysStepDto step : request.getSteps()) {
            String stepId = "WHY-" + problem.getProblemReference() + "-" + String.format("%02d", step.getWhyOrder());
            SupportProblemFiveWhysEntity entity = SupportProblemFiveWhysEntity.builder()
                    .stepId(stepId)
                    .problemId(problemId)
                    .whyOrder(step.getWhyOrder())
                    .question(secretSanitizer.sanitize(step.getQuestion()))
                    .answer(secretSanitizer.sanitize(step.getAnswer()))
                    .evidenceReferenceId(step.getEvidenceReferenceId())
                    .build();
            created.add(fiveWhysRepository.save(entity));
        }

        problemManagementService.logEvent(problemId, "FIVE_WHYS_UPDATED", null, null,
                "Updated Five Whys investigation with " + created.size() + " steps.", principal);

        return created.stream().map(this::toFiveWhysResponse).collect(Collectors.toList());
    }

    private HypothesisResponse toHypothesisResponse(SupportProblemHypothesisEntity entity) {
        return HypothesisResponse.builder()
                .hypothesisId(entity.getHypothesisId())
                .hypothesisReference(entity.getHypothesisReference())
                .problemId(entity.getProblemId())
                .hypothesisOrder(entity.getHypothesisOrder())
                .summary(entity.getSummary())
                .detailedExplanation(entity.getDetailedExplanation())
                .suspectedComponent(entity.getSuspectedComponent())
                .proposedFailureMechanism(entity.getProposedFailureMechanism())
                .supportingEvidence(entity.getSupportingEvidence())
                .contradictingEvidence(entity.getContradictingEvidence())
                .status(entity.getStatus())
                .investigatorId(entity.getInvestigatorId())
                .investigatorName(entity.getInvestigatorName())
                .decisionRationale(entity.getDecisionRationale())
                .confirmedAt(entity.getConfirmedAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private FiveWhysResponse toFiveWhysResponse(SupportProblemFiveWhysEntity entity) {
        return FiveWhysResponse.builder()
                .stepId(entity.getStepId())
                .problemId(entity.getProblemId())
                .whyOrder(entity.getWhyOrder())
                .question(entity.getQuestion())
                .answer(entity.getAnswer())
                .evidenceReferenceId(entity.getEvidenceReferenceId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}
