package com.hyrrapp.modules.recruitment.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.recruitment.dto.ApplicationDocumentDto;
import com.hyrrapp.modules.recruitment.dto.RejectDocumentRequest;
import com.hyrrapp.modules.recruitment.dto.VerifyDocumentRequest;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import com.hyrrapp.modules.recruitment.service.RecruitmentDocumentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping({"/api/recruitment/documents", "/api/v1/recruitment/documents"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruitmentDocumentController {

    private final RecruitmentDocumentService documentService;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;

    private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
        if (userPrincipal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        User user = userRepository.findByEmail(userPrincipal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

        if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
            if (explicitCompanyId != null) return explicitCompanyId;
            return companyRepository.findAll().stream().map(Company::getId).findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("No company found"));
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new UnauthorizedException("Access denied: no active company membership found");
        }
        if (explicitCompanyId != null) {
            boolean belongs = memberships.stream()
                    .anyMatch(m -> m.getCompany() != null && m.getCompany().getId().equals(explicitCompanyId));
            if (!belongs) {
                throw new UnauthorizedException("Access denied: you do not have membership in company " + explicitCompanyId);
            }
            return explicitCompanyId;
        }

        return memberships.get(0).getCompany().getId();
    }

    @PostMapping(value = "/applications/{applicationId}/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> uploadDocument(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "category", required = false) RecruitmentDocumentCategory category,
            @RequestParam(value = "notes", required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationDocumentDto result = documentService.uploadApplicationDocument(
                applicationId, file, category, notes, userPrincipal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Document uploaded successfully", result));
    }

    @GetMapping("/applications/{applicationId}")
    public ResponseEntity<ApiResponse<List<ApplicationDocumentDto>>> getApplicationDocuments(
            @PathVariable Long applicationId,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        List<ApplicationDocumentDto> list = documentService.getApplicationDocuments(
                applicationId, targetCompanyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application documents retrieved successfully", list));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> getDocumentMetadata(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ApplicationDocumentDto meta = documentService.getDocumentMetadata(
                id, targetCompanyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Document metadata retrieved successfully", meta));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ApplicationDocumentDto meta = documentService.getDocumentMetadata(
                id, targetCompanyId, userPrincipal.getUsername());
        byte[] content = documentService.downloadDocument(
                id, targetCompanyId, userPrincipal.getUsername());

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "document.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/octet-stream"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @GetMapping("/{id}/preview")
    public ResponseEntity<byte[]> previewDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ApplicationDocumentDto meta = documentService.getDocumentMetadata(
                id, targetCompanyId, userPrincipal.getUsername());
        byte[] content = documentService.downloadDocument(
                id, targetCompanyId, userPrincipal.getUsername());

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "document.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/pdf"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + safeFilename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }

    @PostMapping("/{id}/verify")
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> verifyDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @RequestBody(required = false) VerifyDocumentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ApplicationDocumentDto updated = documentService.verifyDocument(
                id, targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Document evidence verified successfully", updated));
    }

    @PostMapping("/{id}/reject")
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> rejectDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @Valid @RequestBody RejectDocumentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        ApplicationDocumentDto updated = documentService.rejectDocument(
                id, targetCompanyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Document evidence rejected", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deactivateDocument(
            @PathVariable Long id,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long targetCompanyId = resolveUserCompanyId(userPrincipal, companyId);
        documentService.deactivateDocument(id, targetCompanyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Document deactivated successfully", null));
    }
}

