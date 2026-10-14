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

    @GetMapping("/workflow")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto>> getActiveWorkflow(
            @RequestParam(required = false) Long companyId,
            Authentication authentication) {
        String userEmail = authentication.getName();
        com.hyrrapp.modules.company.dto.ActiveWorkflowCaseDto workflow;
        if (companyId != null) {
            workflow = stateMachineService.getActiveWorkflowForCompany(companyId, userEmail);
        } else {
            workflow = stateMachineService.getActiveWorkflowForUser(userEmail);
        }
        return ResponseEntity.ok(ApiResponse.success("Verification workflow retrieved", workflow));
    }

    @GetMapping("/workflow/stages/{stageKey}")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> getStageDetails(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            Authentication authentication) {
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.getStageDetails(companyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage details retrieved", stage));
    }

    @PostMapping("/workflow/stages/{stageKey}/start")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> startStage(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            Authentication authentication) {
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.startStage(companyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Verification stage started", stage));
    }

    @PutMapping("/workflow/stages/{stageKey}/save")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> saveStageData(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            @RequestBody com.hyrrapp.modules.company.dto.SaveStageDataRequest request,
            Authentication authentication) {
        String data = request.getStageData();
        if (data == null && request.getDataMap() != null) {
            try {
                data = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(request.getDataMap());
            } catch (Exception ignored) {}
        }
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.saveStageData(companyId, stageKey, data, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage progress saved", stage));
    }

    @PostMapping("/workflow/stages/{stageKey}/submit")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> submitStage(
            @PathVariable String stageKey,
            @RequestParam Long companyId,
            @RequestBody(required = false) com.hyrrapp.modules.company.dto.SubmitStageRequest request,
            Authentication authentication) {
        if (request == null || !request.isDeclarationAccepted()) {
            throw new com.hyrrapp.common.exception.BadRequestException("Accept the declaration before submitting this stage.");
        }
        com.hyrrapp.modules.company.dto.StageExecutionDto current = stateMachineService.getStageDetails(companyId, stageKey, authentication.getName());
        com.hyrrapp.modules.company.dto.StageSubmissionRequest contractRequest = com.hyrrapp.modules.company.dto.StageSubmissionRequest.builder()
                .stageKey(stageKey)
                .declarationAccepted(true)
                .submissionNotes(request.getSubmissionNotes())
                .stageData(current.getStageDataMap() != null ? current.getStageDataMap() : Map.of())
                .build();
        contractService.submitVerificationStage(companyId, stageKey, contractRequest, authentication.getName());
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.getStageDetails(companyId, stageKey, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage submitted for verification review", stage));
    }

    @PostMapping("/workflow/stages/{stageKey}/review")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.StageExecutionDto>> reviewStage(
            @PathVariable String stageKey,
            @RequestParam Long caseId,
            @jakarta.validation.Valid @RequestBody com.hyrrapp.modules.company.dto.StageReviewDecisionRequest decision,
            Authentication authentication) {
        com.hyrrapp.modules.company.dto.StageExecutionDto stage = stateMachineService.reviewStage(caseId, stageKey, decision, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Stage review recorded successfully", stage));
    }

    @PostMapping("/workflow/reopen")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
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
        List<Map<String, Object>> history = stateMachineService.getWorkflowHistory(companyId, authentication.getName());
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
            Authentication authentication) {
        String notes = request != null ? request.get("notes") : null;
        com.hyrrapp.modules.company.dto.VerificationCaseWorkspaceResponse workspace = companyRegistrationService.resubmitCase(authentication.getName(), notes);
        return ResponseEntity.ok(ApiResponse.success("Verification case resubmitted successfully", workspace));
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<VerificationCaseResponse>> getVerificationStatus(Authentication authentication) {
        String userEmail = authentication.getName();
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userEmail));

        CompanyVerificationCase vCase = caseRepository.findByOwnerUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Verification case not found for user: " + userEmail));

        VerificationCaseResponse response = adminVerificationService.getVerificationCaseDetails(vCase.getId());
        return ResponseEntity.ok(ApiResponse.success("Verification status retrieved", response));
    }

    @GetMapping("/cases/{caseId}")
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
    public ResponseEntity<ApiResponse<List<VerificationDocumentResponse>>> getDocuments(
            @RequestParam Long caseId,
            Authentication authentication) {
        List<VerificationDocumentResponse> docs = documentService.getDocumentsForCase(caseId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Documents retrieved", docs));
    }

    @PostMapping("/documents")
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
    public ResponseEntity<Resource> downloadDocument(@PathVariable Long id, Authentication authentication) {
        VerificationDocument doc = documentService.getDocumentForDownload(id, authentication.getName());

        ByteArrayResource resource = new ByteArrayResource(doc.getFileData());

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(doc.getMimeType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + doc.getOriginalFileName() + "\"")
                .body(resource);
    }

    @GetMapping("/documents/{id}")
    public ResponseEntity<ApiResponse<VerificationDocumentResponse>> getDocumentMetadata(
            @PathVariable Long id,
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.getDocumentMetadata(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document metadata retrieved", doc));
    }

    @GetMapping("/cases/{caseId}/documents/{docType}/versions")
    public ResponseEntity<ApiResponse<List<VerificationDocumentResponse>>> getDocumentVersions(
            @PathVariable Long caseId,
            @PathVariable VerificationDocumentType docType,
            Authentication authentication) {
        List<VerificationDocumentResponse> versions = documentService.getDocumentVersions(caseId, docType, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document versions retrieved successfully", versions));
    }

    @DeleteMapping("/documents/{id}")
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
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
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
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<StageExecutionDto>> recordReviewerDecision(
            @PathVariable Long caseId,
            @PathVariable String stageKey,
            @Valid @RequestBody StageDecisionRequest request,
            Authentication authentication) {
        StageExecutionDto result = contractService.recordReviewerDecision(caseId, stageKey, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Reviewer decision recorded successfully", result));
    }

    @PostMapping("/review/cases/{caseId}/clarification")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> requestReviewerClarification(
            @PathVariable Long caseId,
            @Valid @RequestBody ClarificationRequest request,
            Authentication authentication) {
        contractService.requestReviewerClarification(caseId, request, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Clarification request sent to company successfully", null));
    }
}
