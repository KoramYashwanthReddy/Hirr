package com.hyrrapp.modules.candidate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.dto.ApplicationDocumentDto;
import com.hyrrapp.modules.recruitment.enums.RecruitmentDocumentCategory;
import com.hyrrapp.modules.recruitment.service.RecruitmentDocumentService;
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
@RequestMapping({"/api/v1/candidates/applications/{applicationId}/documents", "/api/candidates/applications/{applicationId}/documents"})
@PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class CandidateApplicationDocumentController {

    private final RecruitmentDocumentService documentService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> uploadApplicationDocument(
            @PathVariable Long applicationId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "category", required = false) RecruitmentDocumentCategory category,
            @RequestParam(value = "notes", required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationDocumentDto result = documentService.uploadApplicationDocument(
                applicationId, file, category, notes, userPrincipal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Application document uploaded successfully", result));
    }

    @PostMapping("/attach")
    public ResponseEntity<ApiResponse<ApplicationDocumentDto>> attachExistingDocument(
            @PathVariable Long applicationId,
            @RequestParam Long userDocumentId,
            @RequestParam(value = "category", required = false) RecruitmentDocumentCategory category,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        ApplicationDocumentDto result = documentService.attachExistingCandidateDocument(
                applicationId, userDocumentId, category, userPrincipal.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Candidate document attached to application successfully", result));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ApplicationDocumentDto>>> listMyApplicationDocuments(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<ApplicationDocumentDto> list = documentService.getCandidateApplicationDocuments(
                applicationId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Application documents retrieved successfully", list));
    }

    @GetMapping("/{id}/download")
    public ResponseEntity<byte[]> downloadMyDocument(
            @PathVariable Long applicationId,
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        byte[] content = documentService.downloadCandidateDocument(id, userPrincipal.getUsername());

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"application_document_" + id + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }
}

