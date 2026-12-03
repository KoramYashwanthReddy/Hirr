package com.hyrrapp.modules.support.verification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.support.verification.dto.VerificationFoundationDtos;
import com.hyrrapp.modules.support.verification.service.VerificationFoundationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/verification-foundation")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN')")
public class VerificationFoundationController {
    private final VerificationFoundationService service;

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<VerificationFoundationDtos.Summary>> summary() {
        return ResponseEntity.ok(ApiResponse.success("Verification foundation summary retrieved", service.assess()));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<List<VerificationFoundationDtos.Run>>> history() {
        return ResponseEntity.ok(ApiResponse.success("Verification run history retrieved", service.history()));
    }

    @PostMapping("/assess")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<VerificationFoundationDtos.Run>> assess(
            @Valid @RequestBody(required = false) VerificationFoundationDtos.AssessmentRequest request,
            Authentication authentication) {
        String actor = authentication == null ? "authenticated-operator" : authentication.getName();
        return ResponseEntity.ok(ApiResponse.success("Verification environment assessment recorded", service.executeAssessment(actor, request)));
    }
}
