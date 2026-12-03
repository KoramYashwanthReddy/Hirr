package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminVerificationService {

    private final CompanyVerificationCaseRepository caseRepository;
    private final VerificationStageRepository stageRepository;
    private final VerificationDocumentRepository documentRepository;
    private final VerificationAuditEventRepository auditEventRepository;
    private final VerificationSignalRepository signalRepository;
    private final VerificationChangeRequestRepository changeRequestRepository;
    private final UserRepository userRepository;
    private final CompanyWorkflowEngineService workflowEngine;
    private final VerificationDocumentService documentService;
    private final VerificationAuditService auditService;
    private final CompanyMemberRepository companyMemberRepository;

    @Transactional(readOnly = true)
    public PageResponse<VerificationCaseResponse> searchVerificationCases(
            VerificationCaseStatus status,
            VerificationStageType stage,
            String query,
            Pageable pageable) {

        String searchTerm = (query != null && !query.isBlank()) ? "%" + query.trim().toLowerCase() + "%" : null;

        Page<CompanyVerificationCase> page = caseRepository.searchCases(status, stage, searchTerm, pageable);
        return PageResponse.of(page, this::mapToSummaryResponse);
    }

    @Transactional(readOnly = true)
    public VerificationCaseResponse getVerificationCaseDetails(Long caseId) {
        CompanyVerificationCase vCase = caseRepository.findByIdWithCompany(caseId)
                .or(() -> caseRepository.findByCompanyIdWithCompany(caseId))
                .or(() -> caseRepository.findByCaseNumberWithCompany("HIRR-VER-" + caseId))
                .or(() -> caseRepository.findByCaseNumberWithCompany(String.valueOf(caseId)))
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));

        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse getVerificationStatusForUser(String userEmail) {
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        CompanyVerificationCase vCase = caseRepository.findByOwnerUserIdWithCompany(user.getId())
                .or(() -> companyMemberRepository.findByUserId(user.getId()).stream().findFirst()
                        .map(CompanyMember::getCompanyId)
                        .flatMap(caseRepository::findByCompanyIdWithCompany))
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for user: " + userEmail));

        // Self-heal status sync if company is already verified or active
        if (vCase.getCompany() != null) {
            String cVerif = vCase.getCompany().getVerification();
            String cStatus = vCase.getCompany().getStatus();
            if ("VERIFIED".equalsIgnoreCase(cVerif) || "ACTIVE".equalsIgnoreCase(cStatus)) {
                if (vCase.getStatus() != VerificationCaseStatus.APPROVED) {
                    vCase.setStatus(VerificationCaseStatus.APPROVED);
                    vCase.setCompletedAt(java.time.LocalDateTime.now());
                    vCase = caseRepository.save(vCase);
                }
            }
        }

        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse approveStage(Long caseId, VerificationStageType stageType, String adminEmail, StageReviewRequest request) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase = workflowEngine.approveStage(caseId, stageType, admin, request != null ? request.getNotes() : null);
        auditService.recordDecisionWithSnapshot(
                vCase,
                "STAGE_APPROVED",
                stageType.name(),
                request != null && request.getNotes() != null ? request.getNotes() : "Stage approved by compliance review",
                admin,
                "SUCCESS",
                request != null ? request.getNotes() : null
        );
        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse approveFullCase(Long caseId, String adminEmail, String notes) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase = caseRepository.findByIdWithCompany(caseId)
                .or(() -> caseRepository.findByCompanyIdWithCompany(caseId))
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        List<VerificationStage> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId());
        for (VerificationStage stage : stages) {
            if (stage.isApplicable() && stage.getStatus() != VerificationStageStatus.APPROVED && stage.getStatus() != VerificationStageStatus.NOT_REQUIRED) {
                stage.setStatus(VerificationStageStatus.APPROVED);
                stage.setReviewedAt(java.time.LocalDateTime.now());
                stage.setReviewedBy(admin);
                stage.setReviewNotes(notes != null ? notes : "Approved by platform administrator");
                stageRepository.save(stage);
            }
        }

        workflowEngine.activateCompany(vCase, admin);

        auditService.recordDecisionWithSnapshot(
                vCase,
                "CASE_APPROVED",
                "FULL_APPROVAL",
                notes != null ? notes : "Verification case fully approved and enterprise license granted.",
                admin,
                "SUCCESS",
                notes
        );

        return mapToFullResponse(caseRepository.findByIdWithCompany(vCase.getId()).orElse(vCase));
    }

    @Transactional
    public VerificationCaseResponse requestChanges(Long caseId, RequestChangesRequest request, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase;
        if (request.getCategory() != null || (request.getRequestedFields() != null && !request.getRequestedFields().isEmpty())) {
            vCase = workflowEngine.requestChangesWithCategory(
                    caseId,
                    request.getStageType(),
                    request.getCategory(),
                    request.getRequestedFields(),
                    request.getReason(),
                    request.getNotes(),
                    admin
            );
        } else {
            vCase = workflowEngine.requestChanges(caseId, request.getStageType(), admin, request.getReason(), request.getNotes());
        }
        auditService.recordDecisionWithSnapshot(
                vCase,
                "CHANGES_REQUESTED",
                request.getStageType() != null ? request.getStageType().name() : "GENERAL",
                request.getReason(),
                admin,
                "PENDING_CORRECTIONS",
                request.getNotes()
        );
        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse escalateCase(Long caseId, EscalateCaseRequest request, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase = workflowEngine.escalateCase(caseId, admin, request != null ? request.getReason() : "Escalated by admin");
        auditService.recordLifecycleEvent(
                vCase,
                "CASE_ESCALATED",
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "GENERAL",
                null,
                null,
                request != null ? request.getReason() : "Case escalated by administrator",
                "Administrative escalation",
                admin
        );
        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse assignReviewer(Long caseId, AssignReviewerRequest request, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        User reviewer = userRepository.findById(request.getReviewerUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reviewer user not found: " + request.getReviewerUserId()));

        CompanyVerificationCase vCase = workflowEngine.assignReviewer(caseId, admin, reviewer);
        auditService.recordLifecycleEvent(
                vCase,
                "REVIEWER_ASSIGNED",
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "GENERAL",
                null,
                null,
                "Case assigned to reviewer " + reviewer.getEmail(),
                "Workload assignment",
                admin
        );
        return mapToFullResponse(vCase);
    }

    @Transactional(readOnly = true)
    public List<VerificationDocumentResponse> getDocumentVersionHistory(Long caseId, VerificationDocumentType docType) {
        return documentRepository.findByVerificationCaseIdAndDocumentTypeOrderByVersionNumberDesc(caseId, docType)
                .stream()
                .map(document -> documentService.mapToDocumentResponse(document, true))
                .collect(Collectors.toList());
    }

    @Transactional
    public VerificationCaseResponse rejectCase(Long caseId, RejectCaseRequest request, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase = workflowEngine.rejectCase(caseId, admin, request.getReason());
        auditService.recordDecisionWithSnapshot(
                vCase,
                "CASE_REJECTED",
                vCase.getCurrentStage() != null ? vCase.getCurrentStage().name() : "FINAL_DECISION",
                request.getReason(),
                admin,
                "REJECTED",
                request.getReason()
        );
        return mapToFullResponse(vCase);
    }

    @Transactional
    public VerificationCaseResponse addInternalNote(Long caseId, String note, String adminEmail) {
        User admin = getAdminOrThrow(adminEmail);
        CompanyVerificationCase vCase = caseRepository.findByIdWithCompany(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found with ID: " + caseId));

        vCase.setNotes((vCase.getNotes() != null ? vCase.getNotes() + "\n" : "") + "[" + admin.getEmail() + "]: " + note);
        caseRepository.save(vCase);

        workflowEngine.logAuditEvent(vCase, admin.getEmail(), "NOTE_ADDED", vCase.getCurrentStage().name(), "Internal note added: " + note);
        return mapToFullResponse(vCase);
    }

    private User getAdminOrThrow(String email) {
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found: " + email));
    }

    private VerificationCaseResponse mapToSummaryResponse(CompanyVerificationCase vCase) {
        return VerificationCaseResponse.builder()
                .id(vCase.getId())
                .caseNumber(vCase.getCaseNumber())
                .companyId(vCase.getCompany().getId())
                .companyName(vCase.getCompany().getName())
                .legalName(vCase.getCompany().getLegalRegisteredName())
                .website(vCase.getCompany().getWebsite())
                .domain(vCase.getCompany().getDomain())
                .country(vCase.getCompany().getCountry())
                .ownerUserId(vCase.getOwnerUser().getId())
                .ownerName(vCase.getOwnerUser().getName())
                .ownerEmail(vCase.getOwnerUser().getEmail())
                .status(vCase.getStatus())
                .currentStage(vCase.getCurrentStage())
                .priority(vCase.getPriority())
                .submittedAt(vCase.getSubmittedAt())
                .lastReviewedAt(vCase.getLastReviewedAt())
                .completedAt(vCase.getCompletedAt())
                .build();
    }

    private VerificationCaseResponse mapToFullResponse(CompanyVerificationCase vCase) {
        List<VerificationStageResponse> stages = stageRepository.findByVerificationCaseIdOrderBySequenceAsc(vCase.getId())
                .stream().map(s -> VerificationStageResponse.builder()
                        .id(s.getId())
                        .stageType(s.getStageType())
                        .sequence(s.getSequence())
                        .status(s.getStatus())
                        .submittedAt(s.getSubmittedAt())
                        .reviewedAt(s.getReviewedAt())
                        .reviewedByEmail(s.getReviewedBy() != null ? s.getReviewedBy().getEmail() : null)
                        .reviewNotes(s.getReviewNotes())
                        .build())
                .collect(Collectors.toList());

        List<VerificationDocumentResponse> docs = documentRepository.findByVerificationCaseIdOrderByUploadedAtDesc(vCase.getId())
                .stream().map(documentService::mapToDocumentResponse)
                .collect(Collectors.toList());

        List<VerificationAuditEventResponse> auditEvents = auditEventRepository.findByVerificationCaseIdOrderByCreatedAtDesc(vCase.getId())
                .stream().map(e -> VerificationAuditEventResponse.builder()
                        .id(e.getId())
                        .actorEmail(e.getActorEmail())
                        .action(e.getAction())
                        .stage(e.getStage())
                        .details(e.getDetails())
                        .createdAt(e.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<VerificationSignalResponse> signals = signalRepository.findByVerificationCaseId(vCase.getId())
                .stream().map(sig -> VerificationSignalResponse.builder()
                        .id(sig.getId())
                        .signalType(sig.getSignalType())
                        .status(sig.getStatus())
                        .details(sig.getDetails())
                        .createdAt(sig.getCreatedAt())
                        .build())
                .collect(Collectors.toList());

        List<VerificationChangeRequestResponse> changeRequests = changeRequestRepository.findByVerificationCaseIdOrderByCreatedAtDesc(vCase.getId())
                .stream().map(cr -> VerificationChangeRequestResponse.builder()
                        .id(cr.getId())
                        .verificationCaseId(cr.getVerificationCase().getId())
                        .caseId(cr.getVerificationCase().getId())
                        .stageType(cr.getStageType())
                        .targetStage(cr.getStageType())
                        .category(cr.getCategory())
                        .requestedFields(cr.getRequestedFields() != null ? List.of(cr.getRequestedFields().split(",")) : List.of())
                        .reason(cr.getReason())
                        .status(cr.getStatus())
                        .requestedByEmail(cr.getRequestedBy() != null ? cr.getRequestedBy().getEmail() : null)
                        .createdAt(cr.getCreatedAt())
                        .resolvedAt(cr.getResolvedAt())
                        .build())
                .collect(Collectors.toList());

        return VerificationCaseResponse.builder()
                .id(vCase.getId())
                .caseNumber(vCase.getCaseNumber())
                .companyId(vCase.getCompany().getId())
                .companyName(vCase.getCompany().getName())
                .legalName(vCase.getCompany().getLegalRegisteredName())
                .website(vCase.getCompany().getWebsite())
                .domain(vCase.getCompany().getDomain())
                .country(vCase.getCompany().getCountry())
                .ownerUserId(vCase.getOwnerUser().getId())
                .ownerName(vCase.getOwnerUser().getName())
                .ownerEmail(vCase.getOwnerUser().getEmail())
                .ownerPhone(vCase.getOwnerUser().getPhone())
                .assignedReviewerId(vCase.getAssignedReviewer() != null ? vCase.getAssignedReviewer().getId() : null)
                .assignedReviewerEmail(vCase.getAssignedReviewer() != null ? vCase.getAssignedReviewer().getEmail() : null)
                .assignedReviewerName(vCase.getAssignedReviewer() != null ? vCase.getAssignedReviewer().getName() : null)
                .status(vCase.getStatus())
                .currentStage(vCase.getCurrentStage())
                .priority(vCase.getPriority())
                .notes(vCase.getNotes())
                .rejectionReason(vCase.getRejectionReason())
                .submittedAt(vCase.getSubmittedAt())
                .lastReviewedAt(vCase.getLastReviewedAt())
                .completedAt(vCase.getCompletedAt())
                .stages(stages)
                .documents(docs)
                .auditEvents(auditEvents)
                .signals(signals)
                .changeRequests(changeRequests)
                .build();
    }
}
