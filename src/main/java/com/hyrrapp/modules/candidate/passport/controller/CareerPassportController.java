package com.hyrrapp.modules.candidate.passport.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.candidate.passport.dto.*;
import com.hyrrapp.modules.candidate.passport.service.CareerPassportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class CareerPassportController {

    private final CareerPassportService careerPassportService;

    // --- Career Passport Workspace ---

    @GetMapping("/api/v1/candidates/passport/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CareerPassportSummaryDto>> getCareerPassport(
            @AuthenticationPrincipal UserPrincipal principal) {
        CareerPassportSummaryDto summary = careerPassportService.getCareerPassport(principal);
        return ResponseEntity.ok(ApiResponse.success("Career Passport retrieved successfully", summary));
    }

    @GetMapping("/api/v1/candidates/passport/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CareerPassportExportDto>> exportCareerPassport(
            @AuthenticationPrincipal UserPrincipal principal) {
        CareerPassportExportDto exportDto = careerPassportService.exportCareerPassport(principal);
        return ResponseEntity.ok(ApiResponse.success("Career Passport exported successfully", exportDto));
    }

    // --- Cover Letter Kit ---

    @GetMapping("/api/v1/candidates/passport/cover-letters")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateCoverLetterDto>>> getCoverLetters(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CandidateCoverLetterDto> coverLetters = careerPassportService.getCoverLetters(principal);
        return ResponseEntity.ok(ApiResponse.success("Cover letters retrieved successfully", coverLetters));
    }

    @GetMapping("/api/v1/candidates/passport/cover-letters/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateCoverLetterDto>> getCoverLetter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        CandidateCoverLetterDto coverLetter = careerPassportService.getCoverLetter(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Cover letter retrieved successfully", coverLetter));
    }

    @PostMapping("/api/v1/candidates/passport/cover-letters")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateCoverLetterDto>> createCoverLetter(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody CreateCoverLetterRequest request) {
        CandidateCoverLetterDto created = careerPassportService.createCoverLetter(principal, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Cover letter created successfully", created));
    }

    @PutMapping("/api/v1/candidates/passport/cover-letters/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateCoverLetterDto>> updateCoverLetter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id,
            @Valid @RequestBody CreateCoverLetterRequest request) {
        CandidateCoverLetterDto updated = careerPassportService.updateCoverLetter(principal, id, request);
        return ResponseEntity.ok(ApiResponse.success("Cover letter updated successfully", updated));
    }

    @DeleteMapping("/api/v1/candidates/passport/cover-letters/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteCoverLetter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        careerPassportService.deleteCoverLetter(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Cover letter deleted successfully", null));
    }

    @PutMapping("/api/v1/candidates/passport/cover-letters/{id}/default")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateCoverLetterDto>> setDefaultCoverLetter(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        CandidateCoverLetterDto updated = careerPassportService.setDefaultCoverLetter(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Default cover letter set successfully", updated));
    }

    // --- Reusable Application Answers ---

    @GetMapping("/api/v1/candidates/passport/reusable-answers")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<CandidateReusableAnswerDto>>> getReusableAnswers(
            @AuthenticationPrincipal UserPrincipal principal) {
        List<CandidateReusableAnswerDto> answers = careerPassportService.getReusableAnswers(principal);
        return ResponseEntity.ok(ApiResponse.success("Reusable answers retrieved successfully", answers));
    }

    @PostMapping("/api/v1/candidates/passport/reusable-answers")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CandidateReusableAnswerDto>> saveReusableAnswer(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody SaveReusableAnswerRequest request) {
        CandidateReusableAnswerDto saved = careerPassportService.saveReusableAnswer(principal, request);
        return ResponseEntity.ok(ApiResponse.success("Reusable answer saved successfully", saved));
    }

    @DeleteMapping("/api/v1/candidates/passport/reusable-answers/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteReusableAnswer(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long id) {
        careerPassportService.deleteReusableAnswer(principal, id);
        return ResponseEntity.ok(ApiResponse.success("Reusable answer deleted successfully", null));
    }

    @DeleteMapping("/api/v1/candidates/passport/reusable-answers/key/{key}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteReusableAnswerByKey(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable String key) {
        careerPassportService.deleteReusableAnswerByKey(principal, key);
        return ResponseEntity.ok(ApiResponse.success("Reusable answer deleted successfully", null));
    }

    // --- Application Prefill Kit ---

    @GetMapping("/api/v1/candidates/kit/prefill")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ApplicationPrefillKitDto>> generateApplicationPrefillKit(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam Long jobId) {
        ApplicationPrefillKitDto kit = careerPassportService.generateApplicationPrefillKit(principal, jobId);
        return ResponseEntity.ok(ApiResponse.success("Application prefill kit generated successfully", kit));
    }
}

