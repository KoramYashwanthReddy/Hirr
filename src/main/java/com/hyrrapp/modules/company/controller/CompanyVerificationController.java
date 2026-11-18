package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.VerificationCaseResponse;
import com.hyrrapp.modules.company.dto.VerificationDocumentResponse;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationDocument;
import com.hyrrapp.modules.company.entity.VerificationDocumentType;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.service.AdminVerificationService;
import com.hyrrapp.modules.company.service.VerificationDocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.hyrrapp.modules.company.dto.CompanyAccessPolicyDto;
import com.hyrrapp.modules.company.dto.VerificationArchitectureOverviewDto;
import com.hyrrapp.modules.company.dto.VerificationStageCatalogDto;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import java.util.List;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.service.CompanyVerificationContractService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping({"/api/v1/company-verification", "/api/company-verification"})
@RequiredArgsConstructor
public class CompanyVerificationController {

    private final AdminVerificationService adminVerificationService;
    private final VerificationDocumentService documentService;
    private final CompanyVerificationCaseRepository caseRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.company.service.CompanyRegistrationService companyRegistrationService;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final com.hyrrapp.modules.company.service.VerificationStateMachineService stateMachineService;
    private final CompanyVerificationContractService contractService;
    private final com.hyrrapp.modules.company.service.VerificationCommunicationService communicationService;
    private final com.hyrrapp.modules.company.repository.CompanyMemberRepository companyMemberRepository;
    private final com.hyrrapp.modules.company.service.IdempotencyService idempotencyService;
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    private final com.hyrrapp.modules.company.security.VerificationSecurityService verificationSecurity;
    private final com.hyrrapp.modules.company.service.CompanyVerificationStatusSynchronizationService synchronizationService;

    @GetMapping("/workflow")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto>> getActiveWorkflow(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        String userEmail = authentication.getName();
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, userEmail);
        com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto workflow =
                stateMachineService.getActiveWorkflowForCompany(effectiveCompanyId, userEmail);
        return ResponseEntity.ok(ApiResponse.success("Verification workflow retrieved", workflow));
    }

    @GetMapping({"/workflow/stages/{stageKey}", "/stages/{stageKey}", "/stages/{stageKey}/draft"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> getStageDetails(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.getStageDetails(effectiveCompanyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage details retrieved", stage));
    }

    @PostMapping("/workflow/stages/{stageKey}/start")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> startStage(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.startStage(effectiveCompanyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification stage started", stage));
    }

    @PutMapping({"/workflow/stages/{stageKey}/save", "/stages/{stageKey}/save", "/stages/{stageKey}/draft"})
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> saveStageData(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            @RequestBody com.hyrrapp.modules.company.dto.SaveStageDataRequest request,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        String data = request.getStageData();
        if (data == null && request.getDataMap() != null) {
            try {
                data = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(request.getDataMap());
            } catch (Exception ignored) {}
        }
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.saveStageData(
                effectiveCompanyId, stageKey, data, request.getVersion(), authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage progress saved", stage));
    }

    @PostMapping("/workflow/stages/{stageKey}/submit")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> submitStage(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            @RequestBody(required = false) com.hyrrapp.modules.company.dto.SubmitStageRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {
        if (request == null || !request.isDeclarationAccepted()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Accept the declaration before submitting this stage.");
        }

        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        String actorEmail = authentication.getName();
        String opType = "STAGE_SUBMIT_" + stageKey.toUpperCase();

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<com.hyrrapp.modules.company.service.IdempotencyService.IdempotencyExecutionResult> cached =
                    idempotencyService.startOrCheckOperation(idempotencyKey, opType, actorEmail, request);
            if (cached.isPresent()) {
                try {
                    com.hyrrapp.modules.company.dto.StageExecutionDto cachedDto = objectMapper.readValue(
                            cached.get().getResponsePayload(), com.hyrrapp.modules.company.dto.StageExecutionDto.class);
                    return ResponseEntity.ok(ApiResponse.success("Stage submitted for verification review (idempotent replay)", cachedDto));
                } catch (Exception ignored) {}
            }
        }

        try {
            com.hyrrapp.modules.company.dto.StageExecutionDto current = stateMachineService.getStageDetails(effectiveCompanyId, stageKey, authentication.getName());
            com.hyrrapp.modules.company.dto.StageSubmissionRequest contractRequest = com.hyrrapp.modules.company.dto.StageSubmissionRequest.builder()
                    .stageKey(stageKey)
                    .declarationAccepted(true)
                    .submissionNotes(request.getSubmissionNotes())
                    .stageData(current.getStageDataMap() != null ? current.getStageDataMap() : Map.of())
                    .build();
            contractService.submitVerificationStage(effectiveCompanyId, stageKey, contractRequest, authentication.getName());
            com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.getStageDetails(effectiveCompanyId, stageKey, authentication.getName());

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, stage, 200, String.valueOf(effectiveCompanyId));
            }

            return ResponseEntity.ok(ApiResponse.success("Stage submitted for verification review", stage));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    @PostMapping("/workflow/stages/{stageKey}/review")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canReviewCase(#caseId)")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> reviewStage(
            @PathVariable String stageKey,
            @RequestParam Long caseId,
            @jakarta.validation.Valid @RequestBody com.hyrrapp.modules.company.dto.StageReviewDecisionRequest decision,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {

        String actorEmail = authentication.getName();
        String opType = "STAGE_REVIEW_" + stageKey.toUpperCase();

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<com.hyrrapp.modules.company.service.IdempotencyService.IdempotencyExecutionResult> cached =
                    idempotencyService.startOrCheckOperation(idempotencyKey, opType, actorEmail, decision);
            if (cached.isPresent()) {
                try {
                    com.hyrrapp.modules.company.dto.StageExecutionDto cachedDto = objectMapper.readValue(
                            cached.get().getResponsePayload(), com.hyrrapp.modules.company.dto.StageExecutionDto.class);
                    return ResponseEntity.ok(ApiResponse.success("Stage review recorded successfully (idempotent replay)", cachedDto));
                } catch (Exception ignored) {}
            }
        }

        try {
            com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.reviewStage(caseId, stageKey, decision, authentication.getName());

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, stage, 200, String.valueOf(caseId));
            }

            return ResponseEntity.ok(ApiResponse.success("Stage review recorded successfully", stage));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    @PostMapping("/workflow/reopen")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.hasPermission('verification.decision.override') or @verificationSecurity.hasPermission('verification.decision.approve')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto>> reopenWorkflow(
            @RequestParam Long caseId,
            @jakarta.validation.Valid @RequestBody com.hyrrapp.modules.company.dto.ReopenWorkflowRequest request,
            Authentication authentication) {
        com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto workflow = stateMachineService.reopenWorkflow(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification workflow reopened", workflow));
    }

    @GetMapping("/workflow/history")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getWorkflowHistory(
            @RequestParam Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        List<Map<String, Object>> history = stateMachineService.getWorkflowHistory(effectiveCompanyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Workflow history retrieved", history));
    }

    @GetMapping("/architecture-overview")
    public ResponseEntity<ApiResponse<VerificationArchitectureOverviewDto>> getArchitectureOverview() {
        VerificationArchitectureOverviewDto overview = companyAccessPolicyService.getArchitectureOverview();
        return ResponseEntity.ok(ApiResponse.success("Verification architecture overview retrieved", overview));
    }

    @GetMapping("/access-policy")
    public ResponseEntity<ApiResponse<CompanyAccessPolicyDto>> getAccessPolicy(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        String userEmail = authentication != null ? authentication.getName() : null;
        CompanyAccessPolicyDto policy;
        if (companyId != null) {
            policy = companyAccessPolicyService.evaluateCompanyAccess(companyId, userEmail);
        } else {
            policy = companyAccessPolicyService.evaluateCurrentCompanyAccess(userEmail);
        }
        return ResponseEntity.ok(ApiResponse.success("Company access policy retrieved", policy));
    }

    @PostMapping("/access-policy/evaluate")
    public ResponseEntity<ApiResponse<CompanyAccessPolicyDto>> evaluatePolicyForStatus(
            @RequestBody(required = false) Map<String, String> request) {
        String status = request != null ? request.get("status") : "SUBMITTED";
        String role = request != null ? request.get("role") : "COMPANY_OWNER";
        CompanyAccessPolicyDto policy = companyAccessPolicyService.evaluatePolicyForStatus(status, role);
        return ResponseEntity.ok(ApiResponse.success("Policy evaluation completed", policy));
    }

    @GetMapping("/stages/catalog")
    public ResponseEntity<ApiResponse<List<VerificationStageCatalogDto>>> getStagesCatalog() {
        List<VerificationStageCatalogDto> catalog = companyAccessPolicyService.getStageCatalog();
        return ResponseEntity.ok(ApiResponse.success("Verification stages catalog retrieved", catalog));
    }

    @GetMapping("/workspace")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse>> getOwnerWorkspace(Authentication authentication) {
        com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse workspace = companyRegistrationService.getOwnerWorkspace(authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification workspace state retrieved", workspace));
    }

    @PostMapping("/resubmit")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse>> resubmitCase(
            @RequestBody(required = false) java.util.Map<String, String> request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            Authentication authentication) {

        String actorEmail = authentication.getName();
        String opType = "VERIFICATION_RESUBMIT";

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            java.util.Optional<com.hyrrapp.modules.company.service.IdempotencyService.IdempotencyExecutionResult> cached =
                    idempotencyService.startOrCheckOperation(idempotencyKey, opType, actorEmail, request);
            if (cached.isPresent()) {
                try {
                    com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse cachedDto = objectMapper.readValue(
                            cached.get().getResponsePayload(), com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse.class);
                    return ResponseEntity.ok(ApiResponse.success("Verification case resubmitted successfully (idempotent replay)", cachedDto));
                } catch (Exception ignored) {}
            }
        }

        try {
            String notes = request != null ? request.get("notes") : null;
            com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse workspace = companyRegistrationService.resubmitCase(authentication.getName(), notes);

            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.completeOperation(idempotencyKey, opType, actorEmail, workspace, 200, null);
            }

            return ResponseEntity.ok(ApiResponse.success("Verification case resubmitted successfully", workspace));
        } catch (Exception ex) {
            if (idempotencyKey != null && !idempotencyKey.isBlank()) {
                idempotencyService.failOperation(idempotencyKey, opType, actorEmail, ex.getMessage());
            }
            throw ex;
        }
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> getVerificationStatus(Authentication authentication) {
        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        CompanyVerificationCase vCase = caseRepository.findByOwnerUserId(user.getId())
                .or(() -> companyMemberRepository.findByUserId(user.getId()).stream().findFirst()
                        .flatMap(m -> caseRepository.findByCompanyId(m.getCompany().getId())))
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for user: " + userEmail));

        VerificationCaseResponse response = adminVerificationService.getVerificationCaseDetails(vCase.getId());
        return ResponseEntity.ok(ApiResponse.success("Verification status retrieved", response));
    }

    @GetMapping("/cases/{caseId}")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.application.read')")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> getCaseDetails(
            @PathVariable Long caseId,
            Authentication authentication) {
        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));

        documentService.validateOwnershipOrAdmin(vCase, user);

        VerificationCaseResponse response = adminVerificationService.getVerificationCaseDetails(caseId);
        return ResponseEntity.ok(ApiResponse.success("Case details retrieved", response));
    }

    @GetMapping("/documents")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.document.read_authorized')")
    public ResponseEntity<ApiResponse<List<VerificationDocumentResponse>>> getDocuments(
            @RequestParam Long caseId,
            Authentication authentication) {
        List<VerificationDocumentResponse> docs = documentService.getDocumentsForCase(caseId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Documents retrieved", docs));
    }

    @PostMapping("/documents")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.document.upload_own_company')")
    public ResponseEntity<ApiResponse<VerificationDocumentResponse>> uploadDocument(
            @RequestParam Long caseId,
            @RequestParam VerificationDocumentType documentType,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String stageKey,
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.uploadDocument(caseId, documentType, file, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification document uploaded successfully", doc));
    }

    @GetMapping("/documents/{id}/download")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.download_authorized')")
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id, Authentication authentication) {
        VerificationDocument doc = documentService.getDocumentForDownload(id, authentication.getName());
        ByteArrayResource resource = new ByteArrayResource(doc.getFileData());
        String safeFilename = VerificationDocumentService.sanitizeFilenameForHeader(doc.getOriginalFileName());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, max-age=0, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.EXPIRES, "0")
                .body(resource);
    }

    @GetMapping("/documents/{id}/preview")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.read_authorized')")
    public ResponseEntity<Resource> previewDocument(@PathVariable Long id, Authentication authentication) {
        VerificationDocument doc = documentService.getDocumentForPreview(id, authentication.getName());
        ByteArrayResource resource = new ByteArrayResource(doc.getFileData());
        String safeFilename = VerificationDocumentService.sanitizeFilenameForHeader(doc.getOriginalFileName());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeFilename + "\"")
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'; sandbox; base-uri 'none'; frame-ancestors 'self'")
                .header("X-Content-Type-Options", "nosniff")
                .header("X-Frame-Options", "SAMEORIGIN")
                .header(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, max-age=0, must-revalidate")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header(HttpHeaders.EXPIRES, "0")
                .body(resource);
    }

    @PostMapping("/documents/{id}/replace")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.upload_own_company')")
    public ResponseEntity<ApiResponse<VerificationDocumentResponse>> replaceDocument(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.replaceDocument(id, file, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification document replaced successfully", doc));
    }

    @PostMapping("/documents/{id}/restore")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.upload_own_company')")
    public ResponseEntity<ApiResponse<VerificationDocumentResponse>> restoreDocument(
            @PathVariable Long id,
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.restoreDocument(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification document restored successfully", doc));
    }

    @GetMapping("/documents/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.read_authorized')")
    public ResponseEntity<ApiResponse<VerificationDocumentResponse>> getDocumentMetadata(
            @PathVariable Long id,
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.getDocumentMetadata(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document metadata retrieved", doc));
    }

    @GetMapping("/cases/{caseId}/documents/{docType}/versions")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessCase(#caseId, 'verification.document.read_authorized')")
    public ResponseEntity<ApiResponse<List<VerificationDocumentResponse>>> getDocumentVersions(
            @PathVariable Long caseId,
            @PathVariable VerificationDocumentType docType,
            Authentication authentication) {
        List<VerificationDocumentResponse> versions = documentService.getDocumentVersions(caseId, docType, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document versions retrieved successfully", versions));
    }

    @DeleteMapping("/documents/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canAccessDocument(#id, 'verification.document.delete_authorized')")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(@PathVariable Long id, Authentication authentication) {
        documentService.deleteDocument(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document archived successfully", null));
    }

    // =========================================================================
    // MODULE 4 — VERIFICATION API CONTRACTS & DTO ENDPOINTS
    // =========================================================================

    @GetMapping("/overview")
    public ResponseEntity<ApiResponse<VerificationOverviewResponse>> getVerificationOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        VerificationOverviewResponse overview = contractService.getVerificationOverview(companyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification overview retrieved successfully", overview));
    }

    @GetMapping("/stages")
    public ResponseEntity<ApiResponse<List<StageExecutionDto>>> getVerificationStages(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        List<StageExecutionDto> stages = contractService.getVerificationStages(companyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification stages retrieved successfully", stages));
    }

    @GetMapping("/stages/{stageKey}/requirements")
    public ResponseEntity<ApiResponse<VerificationStageRequirementResponse>> getStageRequirements(
            @PathVariable String stageKey,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        VerificationStageRequirementResponse requirements = contractService.getStageRequirements(companyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage requirements retrieved successfully", requirements));
    }

    @GetMapping("/company-info")
    public ResponseEntity<ApiResponse<CompanyInformationResponse>> getCompanyInformation(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        CompanyInformationResponse info = contractService.getCompanyInformation(companyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Company verification information retrieved successfully", info));
    }

    @PutMapping("/company-info")
    public ResponseEntity<ApiResponse<CompanyInformationResponse>> updateCompanyInformation(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CompanyInformationUpdateRequest request,
            Authentication authentication) {
        CompanyInformationResponse info = contractService.updateCompanyInformation(companyId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Company verification information updated successfully", info));
    }

    @PostMapping("/stages/{stageKey}/submit")
    public ResponseEntity<ApiResponse<StageSubmissionResponse>> submitVerificationStageContract(
            @PathVariable String stageKey,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody StageSubmissionRequest request,
            Authentication authentication) {
        StageSubmissionResponse response = contractService.submitVerificationStage(companyId, stageKey, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification stage submitted successfully", response));
    }

    @GetMapping("/corrections")
    public ResponseEntity<ApiResponse<List<CorrectionRequirementsResponse>>> getCorrectionRequirements(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        List<CorrectionRequirementsResponse> corrections = contractService.getCorrectionRequirements(companyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Correction requirements retrieved successfully", corrections));
    }

    @PostMapping("/corrections/{correctionId}/respond")
    public ResponseEntity<ApiResponse<CorrectionRequirementsResponse>> respondToCorrection(
            @PathVariable Long correctionId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CorrectionResponseRequest request,
            Authentication authentication) {
        CorrectionRequirementsResponse response = contractService.respondToCorrection(companyId, correctionId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Correction response recorded successfully", response));
    }

    @GetMapping("/evidence")
    public ResponseEntity<ApiResponse<List<EvidenceMetadataResponse>>> getEvidenceMetadata(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String stageKey,
            Authentication authentication) {
        List<EvidenceMetadataResponse> evidence = contractService.getPermittedEvidenceMetadata(companyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Evidence metadata retrieved successfully", evidence));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<VerificationHistoryResponse>>> getVerificationHistory(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        List<VerificationHistoryResponse> history = contractService.getVerificationHistory(companyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification history retrieved successfully", history));
    }

    @GetMapping("/review/cases")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.hasPermission('verification.queue.read')")
    public ResponseEntity<ApiResponse<PageResponse<VerificationCaseResponse>>> getReviewerCases(
            @RequestParam(required = false) VerificationCaseStatus status,
            @RequestParam(required = false) com.hyrrapp.modules.company.entity.VerificationStageType stage,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String sortDir,
            Authentication authentication) {
        PageResponse<VerificationCaseResponse> cases = contractService.getReviewerCases(
                status, stage, search, page, size, sortBy, sortDir, authentication.getName()
        );
        return ResponseEntity.ok(ApiResponse.success("Reviewer verification cases retrieved successfully", cases));
    }

    @PostMapping("/review/cases/{caseId}/stages/{stageKey}/decision")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canReviewCase(#caseId)")
    public ResponseEntity<ApiResponse<StageExecutionDto>> recordReviewerDecision(
            @PathVariable Long caseId,
            @PathVariable String stageKey,
            @Valid @RequestBody StageDecisionRequest request,
            Authentication authentication) {
        StageExecutionDto result = contractService.recordReviewerDecision(caseId, stageKey, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Reviewer decision recorded successfully", result));
    }

    @PostMapping("/review/cases/{caseId}/clarification")
    @org.springframework.security.access.prepost.PreAuthorize("@verificationSecurity.canReviewCase(#caseId)")
    public ResponseEntity<ApiResponse<Void>> requestReviewerClarification(
            @PathVariable Long caseId,
            @Valid @RequestBody ClarificationRequest request,
            Authentication authentication) {
        contractService.requestReviewerClarification(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Clarification request sent to company successfully", null));
    }

    // =========================================================================
    // MODULE 19 — COMPANY VERIFICATION COMMUNICATION CENTER
    // =========================================================================

    @GetMapping("/communications/overview")
    public ResponseEntity<ApiResponse<CommunicationOverviewResponse>> getCommunicationOverview(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        CommunicationOverviewResponse overview = communicationService.getCommunicationOverview(effectiveCompanyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Communication overview retrieved successfully", overview));
    }

    @GetMapping("/communications/conversations")
    public ResponseEntity<ApiResponse<PageResponse<VerificationConversationResponse>>> getConversations(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) com.hyrrapp.modules.company.entity.VerificationStageType stage,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 50));
        PageResponse<VerificationConversationResponse> response = communicationService.getConversations(
                effectiveCompanyId, status, stage, search, authentication.getName(), pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Verification conversations retrieved successfully", response));
    }

    @PostMapping("/communications/conversations")
    public ResponseEntity<ApiResponse<VerificationConversationResponse>> createConversation(
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody CreateConversationRequest request,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        VerificationConversationResponse response = communicationService.createConversation(
                effectiveCompanyId, request, authentication.getName()
        );
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(ApiResponse.success("Verification conversation created successfully", response));
    }

    @GetMapping("/communications/conversations/{conversationId}")
    public ResponseEntity<ApiResponse<VerificationConversationResponse>> getConversation(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        VerificationConversationResponse response = communicationService.getConversation(
                effectiveCompanyId, conversationId, authentication.getName()
        );
        return ResponseEntity.ok(ApiResponse.success("Conversation retrieved successfully", response));
    }

    @GetMapping("/communications/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<PageResponse<VerificationMessageResponse>>> getConversationMessages(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        org.springframework.data.domain.Pageable pageable = org.springframework.data.domain.PageRequest.of(
                Math.max(0, page), Math.min(Math.max(1, size), 100));
        PageResponse<VerificationMessageResponse> messages = communicationService.getConversationMessages(
                effectiveCompanyId, conversationId, authentication.getName(), pageable
        );
        return ResponseEntity.ok(ApiResponse.success("Conversation messages retrieved successfully", messages));
    }

    @PostMapping("/communications/conversations/{conversationId}/messages")
    public ResponseEntity<ApiResponse<VerificationMessageResponse>> sendMessage(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody SendVerificationMessageRequest request,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        VerificationMessageResponse response = communicationService.sendMessage(
                effectiveCompanyId, conversationId, request, authentication.getName()
        );
        return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                .body(ApiResponse.success("Message sent successfully", response));
    }

    @PostMapping("/communications/conversations/{conversationId}/read")
    public ResponseEntity<ApiResponse<Void>> markConversationAsRead(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        communicationService.markConversationAsRead(effectiveCompanyId, conversationId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Conversation marked as read", null));
    }

    @GetMapping("/communications/unread-count")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getUnreadCount(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        long unreadCount = communicationService.getUnreadMessageCount(effectiveCompanyId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Unread count retrieved", Map.of("unreadCount", unreadCount)));
    }

    @GetMapping("/communications/conversations/{conversationId}/participants")
    public ResponseEntity<ApiResponse<List<ConversationParticipantResponse>>> getConversationParticipants(
            @PathVariable Long conversationId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        List<ConversationParticipantResponse> participants = communicationService.getConversationParticipants(
                effectiveCompanyId, conversationId, authentication.getName()
        );
        return ResponseEntity.ok(ApiResponse.success("Conversation participants retrieved successfully", participants));
    }

    @DeleteMapping("/communications/conversations/{conversationId}/messages/{messageId}")
    public ResponseEntity<ApiResponse<Void>> deleteMessage(
            @PathVariable Long conversationId,
            @PathVariable Long messageId,
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
        communicationService.deleteMessage(effectiveCompanyId, conversationId, messageId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Message deleted successfully", null));
    }

    @GetMapping("/cases/{caseId}/sync-status")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.VerificationSyncStatusResponse>> getSyncStatus(
            @PathVariable Long caseId,
            Authentication authentication) {
        CompanyVerificationCase vCase = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found: " + caseId));
        if (vCase.getCompany() != null) {
            verificationSecurity.resolveAuthorizedCompanyId(vCase.getCompany().getId());
        }
        com.hyrrapp.modules.company.dto.VerificationSyncStatusResponse response = synchronizationService.getSyncStatus(caseId);
        return ResponseEntity.ok(ApiResponse.success("Verification sync status retrieved successfully", response));
    }

    @PostMapping("/sync/reconcile")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.ReconciliationReportResponse>> reconcileStatus(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "system";
        if (companyId != null) {
            Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, actor);
            com.hyrrapp.modules.company.dto.ReconciliationReportResponse report = synchronizationService.reconcileCompany(effectiveCompanyId, actor);
            return ResponseEntity.ok(ApiResponse.success("Company verification reconciliation completed", report));
        } else {
            // Reconcile all requires admin permissions
            verificationSecurity.enforcePermission(com.hyrrapp.modules.company.security.VerificationPermission.WORKFLOW_MANAGE);
            com.hyrrapp.modules.company.dto.ReconciliationReportResponse report = synchronizationService.reconcileAll(actor);
            return ResponseEntity.ok(ApiResponse.success("All active verification cases reconciled successfully", report));
        }
    }

    @GetMapping("/sync/health")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSyncHealth(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        if (companyId != null) {
            Long effectiveCompanyId = resolveEffectiveCompanyId(companyId, authentication.getName());
            Optional<CompanyVerificationCase> vCaseOpt = caseRepository.findByCompanyId(effectiveCompanyId);
            if (vCaseOpt.isPresent()) {
                com.hyrrapp.modules.company.dto.VerificationSyncStatusResponse status = synchronizationService.getSyncStatus(vCaseOpt.get().getId());
                return ResponseEntity.ok(ApiResponse.success("Verification sync health retrieved", Map.of(
                        "companyId", effectiveCompanyId,
                        "inSync", status.isInSync(),
                        "authoritativeStatus", status.getAuthoritativeStatus(),
                        "aggregateVersion", status.getAggregateVersion(),
                        "lastSyncedAt", status.getLastSyncedAt() != null ? status.getLastSyncedAt().toString() : "N/A"
                )));
            }
        }
        long total = caseRepository.count();
        return ResponseEntity.ok(ApiResponse.success("Global verification sync health", Map.of(
                "totalCases", total,
                "status", "HEALTHY",
                "timestamp", java.time.LocalDateTime.now().toString()
        )));
    }

    private Long resolveEffectiveCompanyId(Long requestedCompanyId, String userEmail) {
        return verificationSecurity.resolveAuthorizedCompanyId(requestedCompanyId);
    }
}
