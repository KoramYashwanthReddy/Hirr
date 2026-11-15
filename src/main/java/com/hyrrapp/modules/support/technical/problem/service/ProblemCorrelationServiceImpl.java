package com.hyrrapp.modules.support.technical.problem.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.problem.dto.CaseAssociationResponse;
import com.hyrrapp.modules.support.technical.problem.dto.LinkCaseRequest;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemCaseAssociationEntity;
import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEntity;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemCaseAssociationRepository;
import com.hyrrapp.modules.support.technical.problem.repository.SupportProblemRepository;
import com.hyrrapp.modules.support.technical.troubleshooting.sanitizer.DiagnosticSecretSanitizer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProblemCorrelationServiceImpl implements ProblemCorrelationService {

    private final SupportProblemRepository problemRepository;
    private final SupportProblemCaseAssociationRepository caseAssociationRepository;
    private final ProblemManagementService problemManagementService;
    private final DiagnosticSecretSanitizer secretSanitizer;

    @Override
    @Transactional
    public CaseAssociationResponse linkCase(Long problemId, LinkCaseRequest request, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        if (caseAssociationRepository.existsByProblemIdAndCaseId(problemId, request.getCaseId())) {
            throw new IllegalStateException("Case " + request.getCaseId() + " is already associated with problem " + problem.getProblemReference());
        }

        String actorId = principal != null ? String.valueOf(principal.getId()) : "SYSTEM";
        String actorName = principal != null ? (principal.getFirstName() + " " + principal.getLastName()).trim() : "System Automated Engine";

        String assocId = "SPCA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        SupportProblemCaseAssociationEntity entity = SupportProblemCaseAssociationEntity.builder()
                .associationId(assocId)
                .problemId(problemId)
                .caseId(request.getCaseId())
                .caseReference(request.getCaseReference() != null ? request.getCaseReference() : request.getCaseId())
                .caseTitle(secretSanitizer.sanitize(request.getCaseTitle() != null ? request.getCaseTitle() : "Diagnostic Case " + request.getCaseId()))
                .relationshipType(request.getRelationshipType() != null ? request.getRelationshipType() : "SYMPTOM_OF")
                .rationale(secretSanitizer.sanitize(request.getRationale()))
                .associatedById(actorId)
                .associatedByName(actorName)
                .build();

        SupportProblemCaseAssociationEntity saved = caseAssociationRepository.save(entity);

        // Update problem linkedCaseCount
        long count = caseAssociationRepository.countByProblemId(problemId);
        problem.setLinkedCaseCount((int) count);
        if ("IDENTIFIED".equals(problem.getStatus())) {
            problem.setStatus("UNDER_ASSESSMENT");
        }
        problemRepository.save(problem);

        problemManagementService.logEvent(problemId, "CASE_LINKED", null, null,
                "Linked case " + request.getCaseId() + " (" + entity.getRelationshipType() + ")", principal);

        return toResponse(saved);
    }

    @Override
    @Transactional
    public void unlinkCase(Long problemId, String caseId, UserPrincipal principal) {
        SupportProblemEntity problem = problemRepository.findById(problemId)
                .orElseThrow(() -> new IllegalArgumentException("Problem not found with id: " + problemId));

        if (!caseAssociationRepository.existsByProblemIdAndCaseId(problemId, caseId)) {
            throw new IllegalArgumentException("Association not found between problem " + problemId + " and case " + caseId);
        }

        caseAssociationRepository.deleteByProblemIdAndCaseId(problemId, caseId);

        long count = caseAssociationRepository.countByProblemId(problemId);
        problem.setLinkedCaseCount((int) count);
        problemRepository.save(problem);

        problemManagementService.logEvent(problemId, "CASE_UNLINKED", null, null,
                "Unlinked case " + caseId, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaseAssociationResponse> getLinkedCases(Long problemId) {
        return caseAssociationRepository.findByProblemId(problemId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<com.hyrrapp.modules.support.technical.problem.dto.ProblemResponse> getProblemsForCase(String caseId) {
        List<SupportProblemCaseAssociationEntity> assocs = caseAssociationRepository.findByCaseId(caseId);
        List<Long> problemIds = assocs.stream().map(SupportProblemCaseAssociationEntity::getProblemId).distinct().collect(Collectors.toList());
        return problemIds.stream()
                .map(problemManagementService::getProblemById)
                .collect(Collectors.toList());
    }

    private CaseAssociationResponse toResponse(SupportProblemCaseAssociationEntity entity) {
        return CaseAssociationResponse.builder()
                .associationId(entity.getAssociationId())
                .problemId(entity.getProblemId())
                .caseId(entity.getCaseId())
                .caseReference(entity.getCaseReference())
                .caseTitle(entity.getCaseTitle())
                .relationshipType(entity.getRelationshipType())
                .rationale(entity.getRationale())
                .associatedById(entity.getAssociatedById())
                .associatedByName(entity.getAssociatedByName())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
