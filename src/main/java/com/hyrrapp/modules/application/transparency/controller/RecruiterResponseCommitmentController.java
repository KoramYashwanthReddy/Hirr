package com.hyrrapp.modules.application.transparency.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.application.transparency.dto.CreateResponseCommitmentRequest;
import com.hyrrapp.modules.application.transparency.dto.ResponseCommitmentDto;
import com.hyrrapp.modules.application.transparency.dto.ReviseResponseCommitmentRequest;
import com.hyrrapp.modules.application.transparency.service.ApplicationTransparencyService;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@Slf4j
@RequestMapping({"/api/recruiter", "/api/v1/recruiter"})
@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class RecruiterResponseCommitmentController {

    private final ApplicationTransparencyService transparencyService;

    @PostMapping("/applications/{applicationId}/commitments")
    public ResponseEntity<ApiResponse<ResponseCommitmentDto>> createCommitment(
            @PathVariable Long applicationId,
            @Valid @RequestBody CreateResponseCommitmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        ResponseCommitmentDto created = transparencyService.createCommitment(applicationId, request, email);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Response commitment created successfully", created));
    }

    @GetMapping("/applications/{applicationId}/commitments")
    public ResponseEntity<ApiResponse<List<ResponseCommitmentDto>>> getCommitments(
            @PathVariable Long applicationId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        List<ResponseCommitmentDto> commitments = transparencyService.getCommitmentsForApplication(applicationId, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitments retrieved successfully", commitments));
    }

    @PutMapping("/commitments/{commitmentId}/revise")
    public ResponseEntity<ApiResponse<ResponseCommitmentDto>> reviseCommitment(
            @PathVariable Long commitmentId,
            @Valid @RequestBody ReviseResponseCommitmentRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        ResponseCommitmentDto revised = transparencyService.reviseCommitment(commitmentId, request, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitment revised successfully", revised));
    }

    @PostMapping("/commitments/{commitmentId}/fulfill")
    public ResponseEntity<ApiResponse<ResponseCommitmentDto>> fulfillCommitment(
            @PathVariable Long commitmentId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        ResponseCommitmentDto fulfilled = transparencyService.fulfillCommitment(commitmentId, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitment marked as fulfilled", fulfilled));
    }

    @PostMapping("/commitments/{commitmentId}/cancel")
    public ResponseEntity<ApiResponse<ResponseCommitmentDto>> cancelCommitment(
            @PathVariable Long commitmentId,
            @RequestBody(required = false) Map<String, String> body,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String email = userPrincipal != null ? userPrincipal.getUsername() : null;
        String reason = body != null ? body.get("reason") : null;
        ResponseCommitmentDto cancelled = transparencyService.cancelCommitment(commitmentId, reason, email);
        return ResponseEntity.ok(ApiResponse.success("Response commitment cancelled successfully", cancelled));
    }
}

