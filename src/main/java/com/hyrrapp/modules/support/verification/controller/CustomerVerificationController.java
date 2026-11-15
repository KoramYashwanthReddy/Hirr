package com.hyrrapp.modules.support.verification.controller;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.support.verification.dto.*;
import com.hyrrapp.modules.support.verification.service.CustomerVerificationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/verification")
@RequiredArgsConstructor
public class CustomerVerificationController {

    private final CustomerVerificationService verificationService;
    private final UserRepository userRepository;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CustomerVerificationSummaryDto> getSummary() {
        return ResponseEntity.ok(verificationService.getSummary());
    }

    @GetMapping("/policies")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<VerificationPolicyDto>> getPolicies() {
        return ResponseEntity.ok(verificationService.getPolicies());
    }

    @GetMapping("/policies/{operationId}")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<VerificationPolicyDto> getPolicyByOperationId(@PathVariable String operationId) {
        return verificationService.getPolicyByOperationId(operationId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/challenges")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<VerificationChallengeDto>> getChallenges(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String operationId,
            @RequestParam(required = false) Long subjectUserId) {
        return ResponseEntity.ok(verificationService.getChallenges(status, operationId, subjectUserId));
    }

    @GetMapping("/challenges/{challengeId}")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<VerificationChallengeDto> getChallengeById(@PathVariable String challengeId) {
        return verificationService.getChallengeById(challengeId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/challenges/initiate")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<InitiateVerificationResponse> initiateChallenge(
            @Valid @RequestBody InitiateVerificationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String actorEmail = resolveEmail(authentication);
        Long actorId = resolveUserId(actorEmail);
        String clientIp = resolveClientIp(servletRequest);

        InitiateVerificationResponse response = verificationService.initiateChallenge(request, actorId, actorEmail, clientIp);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/challenges/verify")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SubmitVerificationResponse> verifyChallenge(
            @Valid @RequestBody SubmitVerificationRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String actorEmail = resolveEmail(authentication);
        Long actorId = resolveUserId(actorEmail);
        String clientIp = resolveClientIp(servletRequest);

        SubmitVerificationResponse response = verificationService.verifyChallenge(request, actorId, actorEmail, clientIp);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/challenges/{challengeId}/revoke")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<VerificationChallengeDto> revokeChallenge(
            @PathVariable String challengeId,
            @RequestParam(required = false, defaultValue = "Operator requested revocation") String reason,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String actorEmail = resolveEmail(authentication);
        Long actorId = resolveUserId(actorEmail);
        String clientIp = resolveClientIp(servletRequest);

        return verificationService.revokeChallenge(challengeId, actorId, actorEmail, reason, clientIp)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/operations/execute")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SensitiveOperationExecutionResult> executeSensitiveOperation(
            @Valid @RequestBody SensitiveOperationExecutionRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        String actorEmail = resolveEmail(authentication);
        Long actorId = resolveUserId(actorEmail);
        String clientIp = resolveClientIp(servletRequest);

        SensitiveOperationExecutionResult result = verificationService.executeSensitiveOperation(request, actorId, actorEmail, clientIp);
        if (!result.isSuccess()) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(result);
        }
        return ResponseEntity.ok(result);
    }

    @GetMapping("/audit")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<VerificationAuditLogDto>> getAuditLogs(
            @RequestParam(required = false) String challengeId,
            @RequestParam(required = false) Long subjectUserId,
            @RequestParam(required = false) String operationId) {
        return ResponseEntity.ok(verificationService.getAuditLogs(challengeId, subjectUserId, operationId));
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

