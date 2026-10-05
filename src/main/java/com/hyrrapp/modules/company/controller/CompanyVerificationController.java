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

import java.util.List;

@RestController
@RequestMapping("/api/company-verification")
@RequiredArgsConstructor
public class CompanyVerificationController {

    private final AdminVerificationService adminVerificationService;
    private final VerificationDocumentService documentService;
    private final CompanyVerificationCaseRepository caseRepository;
    private final UserRepository userRepository;
    private final com.hyrrapp.modules.company.service.CompanyRegistrationService companyRegistrationService;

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
            Authentication authentication) {
        VerificationDocumentResponse doc = documentService.uploadDocument(caseId, documentType, file, authentication.getName());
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

    @DeleteMapping("/documents/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteDocument(@PathVariable Long id, Authentication authentication) {
        documentService.deleteDocument(id, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Document deleted successfully", null));
    }
}
