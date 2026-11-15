package com.hyrrapp.modules.support.attachment.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.attachment.dto.*;
import com.hyrrapp.modules.support.attachment.service.SupportEvidenceRetentionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller for Module 40: Evidence History, Attachment Integrity & Secure Retention Policies.
 *
 * Invariant: Restricted security diagnostics and audit evidence history are strictly gated
 * behind support authorization and tenant boundaries; customers are barred from accessing raw evidence.
 */
@RestController
@RequestMapping("/api/v1/support")
public class SupportEvidenceRetentionController {

    private final SupportEvidenceRetentionService evidenceRetentionService;

    public SupportEvidenceRetentionController(SupportEvidenceRetentionService evidenceRetentionService) {
        this.evidenceRetentionService = evidenceRetentionService;
    }

    // =========================================================================
    // 1. Evidence History Endpoints (Append-Only)
    // =========================================================================

    @GetMapping("/attachments/{attachmentId}/evidence")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportAttachmentEvidenceDto>> getAttachmentEvidence(
            @PathVariable String attachmentId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        List<SupportAttachmentEvidenceDto> history = evidenceRetentionService.getAttachmentEvidence(
                attachmentId, callerUserId, callerEmail, isSupport, companyScope
        );

        return ResponseEntity.ok(history);
    }

    @GetMapping("/tickets/{ticketReference}/attachments/evidence")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportAttachmentEvidenceDto>> getTicketEvidence(
            @PathVariable String ticketReference,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        List<SupportAttachmentEvidenceDto> history = evidenceRetentionService.getTicketEvidence(
                ticketReference, callerUserId, callerEmail, isSupport, companyScope
        );

        return ResponseEntity.ok(history);
    }

    // =========================================================================
    // 2. Cryptographic Content Integrity Verification (SHA-256)
    // =========================================================================

    @GetMapping("/attachments/{attachmentId}/integrity")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AttachmentIntegrityVerificationResponse> getAttachmentIntegrity(
            @PathVariable String attachmentId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        AttachmentIntegrityVerificationResponse response = evidenceRetentionService.verifyAttachmentIntegrity(
                attachmentId, callerUserId, callerEmail, isSupport, companyScope
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/attachments/{attachmentId}/integrity/verify")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AttachmentIntegrityVerificationResponse> triggerIntegrityVerification(
            @PathVariable String attachmentId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        AttachmentIntegrityVerificationResponse response = evidenceRetentionService.verifyAttachmentIntegrity(
                attachmentId, callerUserId, callerEmail, isSupport, companyScope
        );

        return ResponseEntity.ok(response);
    }

    // =========================================================================
    // 3. Retention Details & Hold Safeguards
    // =========================================================================

    @GetMapping("/attachments/{attachmentId}/retention")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AttachmentRetentionDetailsResponse> getAttachmentRetentionDetails(
            @PathVariable String attachmentId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        boolean isSupport = isSupportStaff(authentication);

        AttachmentRetentionDetailsResponse response = evidenceRetentionService.getAttachmentRetentionDetails(
                attachmentId, callerUserId, callerEmail, isSupport, companyScope
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping("/attachments/{attachmentId}/retention/hold")
    @PreAuthorize("hasAnyRole('SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AttachmentRetentionDetailsResponse> applyRetentionHold(
            @PathVariable String attachmentId,
            @Valid @RequestBody ApplyRetentionHoldRequest request,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveDisplayName(authentication);
        String callerRole = resolveRole(authentication);

        AttachmentRetentionDetailsResponse response = evidenceRetentionService.applyRetentionHold(
                attachmentId, request, callerUserId, callerEmail, callerName, callerRole, companyScope
        );

        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/attachments/{attachmentId}/retention/hold")
    @PreAuthorize("hasAnyRole('SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<AttachmentRetentionDetailsResponse> removeRetentionHold(
            @PathVariable String attachmentId,
            @RequestParam(required = false, defaultValue = "Hold released by authorized supervisor") String reason,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveDisplayName(authentication);
        String callerRole = resolveRole(authentication);

        AttachmentRetentionDetailsResponse response = evidenceRetentionService.removeRetentionHold(
                attachmentId, reason, callerUserId, callerEmail, callerName, callerRole, companyScope
        );

        return ResponseEntity.ok(response);
    }

    // =========================================================================
    // 4. Retention Policy Administration
    // =========================================================================

    @GetMapping("/retention-policies")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<SupportRetentionPolicyDto>> listRetentionPolicies(
            @RequestParam(required = false) String companyScope) {

        List<SupportRetentionPolicyDto> list = evidenceRetentionService.listRetentionPolicies(companyScope);
        return ResponseEntity.ok(list);
    }

    @GetMapping("/retention-policies/{policyId}")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportRetentionPolicyDto> getRetentionPolicy(
            @PathVariable String policyId,
            @RequestParam(required = false) String companyScope) {

        SupportRetentionPolicyDto policy = evidenceRetentionService.getRetentionPolicy(policyId, companyScope);
        return ResponseEntity.ok(policy);
    }

    @PostMapping("/retention-policies")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportRetentionPolicyDto> createRetentionPolicy(
            @Valid @RequestBody CreateRetentionPolicyRequest request,
            @RequestParam(required = false) String companyScope) {

        SupportRetentionPolicyDto created = evidenceRetentionService.createRetentionPolicy(request, companyScope);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/retention-policies/{policyId}")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportRetentionPolicyDto> updateRetentionPolicy(
            @PathVariable String policyId,
            @Valid @RequestBody UpdateRetentionPolicyRequest request,
            @RequestParam(required = false) String companyScope) {

        SupportRetentionPolicyDto updated = evidenceRetentionService.updateRetentionPolicy(policyId, request, companyScope);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/retention/evaluate")
    @PreAuthorize("hasAnyRole('SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<RetentionEvaluationBatchResult> evaluateRetention(
            @RequestParam(defaultValue = "50") int batchLimit,
            @RequestParam(required = false) String companyScope) {

        RetentionEvaluationBatchResult result = evidenceRetentionService.evaluateAndProcessRetentionExpiry(batchLimit, companyScope);
        return ResponseEntity.ok(result);
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    private Long resolveUserId(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.getId();
        }
        if (principal instanceof org.springframework.security.core.userdetails.UserDetails ud) {
            try {
                return Long.parseLong(ud.getUsername());
            } catch (NumberFormatException ignored) {}
        }
        if (auth.getName() != null) {
            try {
                return Long.parseLong(auth.getName());
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private String resolveEmail(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null) {
            return null;
        }
        Object principal = auth.getPrincipal();
        if (principal instanceof UserPrincipal up) {
            return up.getEmail();
        }
        return auth.getName();
    }

    private String resolveDisplayName(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            String first = up.getFirstName() != null ? up.getFirstName() : "";
            String last = up.getLastName() != null ? up.getLastName() : "";
            String full = (first + " " + last).trim();
            if (!full.isEmpty()) return full;
            if (up.getEmail() != null) return up.getEmail();
        }
        String email = resolveEmail(authentication);
        return (email != null && email.contains("@")) ? email.substring(0, email.indexOf('@')) : "Support Personnel";
    }

    private String resolveRole(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null) {
            return "ROLE_SUPPORT_AGENT";
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            String role = ga.getAuthority();
            if (role.contains("SUPER_ADMIN") || role.contains("ADMIN") || role.contains("SUPERVISOR")) {
                return role;
            }
        }
        for (GrantedAuthority ga : auth.getAuthorities()) {
            return ga.getAuthority();
        }
        return "ROLE_SUPPORT_AGENT";
    }

    private boolean isSupportStaff(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getAuthorities() == null || auth.getAuthorities().isEmpty()) {
            return false;
        }
        return auth.getAuthorities().stream().anyMatch(a -> {
            String role = a.getAuthority();
            return role.startsWith("ROLE_SUPPORT_") ||
                    role.equals("ROLE_ADMIN") ||
                    role.equals("ROLE_SUPER_ADMIN") ||
                    role.equals("SUPPORT_AGENT") ||
                    role.equals("SUPPORT_SUPERVISOR") ||
                    role.equals("SUPPORT_ADMIN") ||
                    role.endsWith("_SPECIALIST") ||
                    role.equals("ROLE_CUSTOMER_SUCCESS_MANAGER") ||
                    role.equals("ADMIN");
        });
    }
}
