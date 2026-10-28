package com.hyrrapp.modules.jobs.authenticity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationResponseDto;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationSubmissionDto;
import com.hyrrapp.modules.jobs.authenticity.service.EmployerVerificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class EmployerVerificationController {

    private final EmployerVerificationService verificationService;

    @GetMapping({"/api/v1/employer/verification", "/api/employer/verification"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EmployerVerificationResponseDto>> getVerificationStatus(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = (principal != null) ? principal.getId() : null;
        EmployerVerificationResponseDto response = verificationService.getVerificationStatus(companyId, userId);
        return ResponseEntity.ok(ApiResponse.success("Employer verification status retrieved", response));
    }

    @PostMapping({"/api/v1/employer/verification", "/api/employer/verification"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<EmployerVerificationResponseDto>> submitVerification(
            @Valid @RequestBody EmployerVerificationSubmissionDto submission,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = (principal != null) ? principal.getId() : null;
        Long companyId = submission.getCompanyId();

        EmployerVerificationResponseDto response = verificationService.submitVerification(companyId, userId, submission);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Employer verification submitted successfully for review", response));
    }
}
