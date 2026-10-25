package com.hyrrapp.modules.candidate.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.dto.CandidateResumeDto;
import com.hyrrapp.modules.candidate.service.CandidateResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/candidates")
@RequiredArgsConstructor
public class CandidateResumeController {

    private final CandidateResumeService resumeService;

    @PostMapping(value = "/me/resumes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CandidateResumeDto>> uploadResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description,
            @RequestParam(value = "isPrimary", required = false, defaultValue = "false") Boolean isPrimary) {
        CandidateResumeDto result = resumeService.uploadResume(userPrincipal, file, description, isPrimary);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Resume uploaded successfully", result));
    }

    @PostMapping(value = "/me/resumes/{id}/version", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<CandidateResumeDto>> uploadResumeVersion(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "description", required = false) String description) {
        CandidateResumeDto result = resumeService.uploadResumeVersion(userPrincipal, id, file, description);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("New resume version uploaded successfully", result));
    }

    @GetMapping("/me/resumes")
    public ResponseEntity<ApiResponse<List<CandidateResumeDto>>> listResumes(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CandidateResumeDto> list = resumeService.listResumes(userPrincipal);
        return ResponseEntity.ok(ApiResponse.success("Resumes retrieved successfully", list));
    }

    @GetMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<CandidateResumeDto>> getResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto result = resumeService.getResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume metadata retrieved successfully", result));
    }

    @GetMapping("/me/resumes/{id}/versions")
    public ResponseEntity<ApiResponse<List<CandidateResumeDto>>> getResumeVersions(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        List<CandidateResumeDto> versions = resumeService.getResumeVersions(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume version history retrieved successfully", versions));
    }

    @PutMapping("/me/resumes/{id}/default")
    public ResponseEntity<ApiResponse<Void>> setDefaultResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        resumeService.setDefaultResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Default resume updated successfully", null));
    }

    @DeleteMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        resumeService.deactivateOrDeleteResume(userPrincipal, id);
        return ResponseEntity.ok(ApiResponse.success("Resume deactivated successfully", null));
    }

    @GetMapping("/me/resumes/{id}/download")
    public ResponseEntity<byte[]> downloadMyResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto meta = resumeService.getResume(userPrincipal, id);
        byte[] content = resumeService.downloadResume(userPrincipal, id);

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "resume.pdf";

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(meta.getMimeType() != null ? meta.getMimeType() : "application/pdf"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + safeFilename + "\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @GetMapping("/me/resumes/{id}/preview")
    public ResponseEntity<byte[]> previewMyResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        CandidateResumeDto meta = resumeService.getResume(userPrincipal, id);
        byte[] content = resumeService.previewResume(userPrincipal, id);

        String safeFilename = meta.getOriginalFilename() != null
                ? meta.getOriginalFilename().replaceAll("[^a-zA-Z0-9._-]", "_")
                : "resume.pdf";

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

    @PatchMapping("/me/resumes/{id}")
    public ResponseEntity<ApiResponse<CandidateResumeDto>> updateResumeMetadata(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody com.hyrrapp.modules.candidate.dto.CandidateResumeUpdateRequest request) {
        String originalFilename = request != null ? request.getOriginalFilename() : null;
        String description = request != null ? request.getDescription() : null;
        CandidateResumeDto updated = resumeService.updateResumeMetadata(userPrincipal, id, originalFilename, description);
        return ResponseEntity.ok(ApiResponse.success("Resume updated successfully", updated));
    }

    @PostMapping("/me/resumes/{id}/share")
    public ResponseEntity<ApiResponse<java.util.Map<String, Object>>> createShareToken(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(value = "durationMinutes", required = false, defaultValue = "60") int durationMinutes) {
        String token = resumeService.generateShareToken(userPrincipal, id, durationMinutes);
        String shareUri = "/api/v1/candidates/resumes/shared/" + token;
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Share link generated successfully", java.util.Map.of(
                "token", token,
                "shareUri", shareUri,
                "expiresInMinutes", durationMinutes
        )));
    }

    @DeleteMapping("/me/resumes/{id}/share/{token}")
    public ResponseEntity<ApiResponse<Void>> revokeShareToken(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable String token) {
        resumeService.revokeShareToken(userPrincipal, id, token);
        return ResponseEntity.ok(ApiResponse.success("Share token revoked successfully", null));
    }

    @GetMapping("/resumes/shared/{token}")
    public ResponseEntity<byte[]> viewSharedResume(@PathVariable String token) {
        byte[] content = resumeService.getSharedResumeContent(token);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"shared_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }

    @GetMapping("/applications/{applicationId}/resumes/{id}/download")
    public ResponseEntity<byte[]> downloadApplicationResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long applicationId,
            @PathVariable Long id) {
        byte[] content = resumeService.downloadApplicationResume(userPrincipal, applicationId, id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"application_" + applicationId + "_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .body(content);
    }

    @GetMapping("/applications/{applicationId}/resumes/{id}/preview")
    public ResponseEntity<byte[]> previewApplicationResume(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long applicationId,
            @PathVariable Long id) {
        byte[] content = resumeService.previewApplicationResume(userPrincipal, applicationId, id);

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"application_" + applicationId + "_resume.pdf\"")
                .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(content.length))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; frame-ancestors 'none'; sandbox")
                .header("Cache-Control", "private, no-cache, no-store, must-revalidate")
                .header("X-Frame-Options", "DENY")
                .body(content);
    }
}
