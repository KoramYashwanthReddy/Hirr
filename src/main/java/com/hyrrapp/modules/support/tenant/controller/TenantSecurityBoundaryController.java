package com.hyrrapp.modules.support.tenant.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.tenant.dto.*;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/tenant-isolation")
@RequiredArgsConstructor
public class TenantSecurityBoundaryController {

    private final TenantSecurityBoundaryService boundaryService;
    private final UserRepository userRepository;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TenantIsolationSummaryDto> getSummary() {
        return ResponseEntity.ok(boundaryService.getSummary());
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<TenantSecurityPolicyDto>> getPolicies() {
        return ResponseEntity.ok(boundaryService.getPolicies());
    }

    @GetMapping("/policies/{policyId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TenantSecurityPolicyDto> getPolicyById(@PathVariable String policyId) {
        return boundaryService.getPolicyById(policyId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/contracts")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<CrossServiceContractDto>> getContracts() {
        return ResponseEntity.ok(boundaryService.getContracts());
    }

    @GetMapping("/contracts/{contractId}")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CrossServiceContractDto> getContractById(@PathVariable String contractId) {
        return boundaryService.getContractById(contractId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/audits")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<TenantBoundaryAuditDto>> getAudits(
            @RequestParam(required = false) String targetTenantId,
            @RequestParam(required = false) String result) {
        return ResponseEntity.ok(boundaryService.getAudits(targetTenantId, result));
    }

    @GetMapping("/scopes")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<CompanyTenantScopeDto>> getKnownTenantScopes() {
        return ResponseEntity.ok(boundaryService.getKnownTenantScopes());
    }

    @PostMapping("/verify")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<TenantBoundaryVerificationResult> verifyBoundary(
            @Valid @RequestBody TenantBoundaryVerificationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String actorEmail = resolveEmail(authentication);
        Long actorId = request.getActorUserId() != null ? request.getActorUserId() : resolveUserId(actorEmail);
        String clientIp = resolveClientIp(servletRequest);

        TenantBoundaryVerificationResult result = boundaryService.verifyBoundary(request, actorId, actorEmail, clientIp);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/cross-service/invoke")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CrossServiceCallResult> executeCrossServiceCall(
            @Valid @RequestBody CrossServiceCallRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String clientIp = resolveClientIp(servletRequest);
        CrossServiceCallResult result = boundaryService.executeCrossServiceCall(request, clientIp);
        return ResponseEntity.ok(result);
    }

    private String resolveEmail(Authentication authentication) {
        return authentication != null && authentication.getName() != null
                ? authentication.getName()
                : "admin.support@hyrrapp.com";
    }

    private Long resolveUserId(String email) {
        if (userRepository != null) {
            return userRepository.findByEmail(email).map(User::getId).orElse(2L);
        }
        return 2L;
    }

    private String resolveClientIp(HttpServletRequest request) {
        if (request == null) return "127.0.0.1";
        String xForwarded = request.getHeader("X-Forwarded-For");
        if (xForwarded != null && !xForwarded.isBlank()) {
            return xForwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr() != null ? request.getRemoteAddr() : "127.0.0.1";
    }
}

