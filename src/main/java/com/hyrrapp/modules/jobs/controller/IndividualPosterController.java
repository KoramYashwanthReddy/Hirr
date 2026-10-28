package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.PosterEligibilityDto;
import com.hyrrapp.modules.jobs.dto.PosterVerificationRequest;
import com.hyrrapp.modules.jobs.dto.PosterVerificationResponse;
import com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService;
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
@RequestMapping({"/api/v1/jobs/poster", "/api/jobs/poster"})
@RequiredArgsConstructor
public class IndividualPosterController {

    private final IndividualPosterEligibilityService eligibilityService;

    @GetMapping("/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PosterEligibilityDto>> getEligibility(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String email = userPrincipal != null ? userPrincipal.getUsername() : null;

        PosterEligibilityDto dto = eligibilityService.getEligibility(userId, email);
        return ResponseEntity.ok(ApiResponse.success("Poster eligibility status retrieved successfully", dto));
    }

    @PostMapping("/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> submitVerification(
            @Valid @RequestBody PosterVerificationRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String email = userPrincipal != null ? userPrincipal.getUsername() : null;

        PosterVerificationResponse response = eligibilityService.submitVerificationRequest(userId, email, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Individual job poster verification submitted successfully", response));
    }

    @GetMapping("/verification")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PosterVerificationResponse>> getVerificationDetails(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        PosterVerificationResponse response = eligibilityService.getVerificationDetails(userId);
        return ResponseEntity.ok(ApiResponse.success("Verification details retrieved successfully", response));
    }
}
