package com.hyrrapp.modules.support.foundation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.support.foundation.dto.IamFoundationDtos;
import com.hyrrapp.modules.support.foundation.service.IamFoundationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/iam-foundation")
@RequiredArgsConstructor
public class IamFoundationController {

    private final IamFoundationService foundationService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<IamFoundationDtos.FoundationSummary>> getSummary() {
        return ResponseEntity.ok(ApiResponse.success("IAM foundation summary retrieved", foundationService.getSummary()));
    }

    @GetMapping("/topology")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<List<IamFoundationDtos.ServiceObservation>>> getTopology() {
        return ResponseEntity.ok(ApiResponse.success("IAM runtime topology retrieved", foundationService.getTopology()));
    }

    @GetMapping("/authorities")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<List<IamFoundationDtos.AuthorityObservation>>> getAuthorities() {
        return ResponseEntity.ok(ApiResponse.success("IAM authority observations retrieved", foundationService.getAuthorities()));
    }

    @GetMapping("/evidence")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN')")
    public ResponseEntity<ApiResponse<List<IamFoundationDtos.Evidence>>> getEvidence() {
        return ResponseEntity.ok(ApiResponse.success("IAM foundation evidence retrieved", foundationService.getEvidence()));
    }

    @PostMapping("/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<IamFoundationDtos.FoundationSummary>> verify(
            @Valid @RequestBody(required = false) IamFoundationDtos.VerificationRequest request,
            Authentication authentication) {
        String actor = authentication == null ? "authenticated-operator" : authentication.getName();
        return ResponseEntity.ok(ApiResponse.success("IAM foundation verification completed", foundationService.verify(actor, request)));
    }
}
