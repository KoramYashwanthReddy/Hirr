package com.hyrrapp.modules.application.transparency.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.transparency.dto.ApplicationTransparencySummaryDto;
import com.hyrrapp.modules.application.transparency.dto.ResponseCommitmentDto;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@Slf4j
@RequestMapping({"/api/applications", "/api/v1/applications"})
@RequiredArgsConstructor
public class ApplicationTransparencyController {

    private final ApplicationTransparencyService transparencyService;

    @GetMapping("/{applicationId}/transparency")
    public ResponseEntity<ApiResponse<ApplicationTransparencySummaryDto>> getApplicationTransparency(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        ApplicationTransparencySummaryDto summary = transparencyService.getApplicationTransparency(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Application transparency details retrieved successfully", summary));
    }

    @GetMapping("/{applicationId}/commitments")
    public ResponseEntity<ApiResponse<List<ResponseCommitmentDto>>> getApplicationCommitments(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<ResponseCommitmentDto> commitments = transparencyService.getCommitmentsForApplication(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitments retrieved successfully", commitments));
    }
}

