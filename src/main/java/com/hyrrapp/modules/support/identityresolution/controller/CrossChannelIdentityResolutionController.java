package com.hyrrapp.modules.support.identityresolution.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.identityresolution.dto.*;
import com.hyrrapp.modules.support.identityresolution.service.CrossChannelIdentityResolutionService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/identity-resolution")
public class CrossChannelIdentityResolutionController {

    private final CrossChannelIdentityResolutionService identityService;

    public CrossChannelIdentityResolutionController(CrossChannelIdentityResolutionService identityService) {
        this.identityService = identityService;
    }

    /**
     * Retrieve all channel identities for a customer.
     */
    @GetMapping("/customers/{customerId}/identities")
    @PreAuthorize("@supportSecurity.canViewIdentityResolution(#customerId)")
    public ResponseEntity<List<ChannelIdentityDto>> getCustomerIdentities(
            @PathVariable Long customerId) {
        return ResponseEntity.ok(identityService.getIdentitiesForCustomer(customerId));
    }

    /**
     * Link a new communication channel identity to a customer account.
     */
    @PostMapping("/customers/{customerId}/identities/link")
    @PreAuthorize("@supportSecurity.canManageIdentityLinks(#customerId)")
    public ResponseEntity<ChannelIdentityDto> linkIdentity(
            @PathVariable Long customerId,
            @Valid @RequestBody LinkChannelIdentityRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "link channel identity");

        Long actorUserId = resolveUserId(authentication);
        String actorRole = resolveRole(authentication);

        ChannelIdentityDto result = identityService.linkIdentity(customerId, request, actorUserId, actorRole);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    /**
     * Verify a pending channel identity using challenge evidence or PIN.
     */
    @PostMapping("/identities/{identityId}/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ChannelIdentityDto> verifyIdentity(
            @PathVariable String identityId,
            @Valid @RequestBody VerifyChannelIdentityRequest request,
            Authentication authentication) {

        Long actorUserId = resolveUserId(authentication);
        ChannelIdentityDto result = identityService.verifyIdentity(identityId, request, actorUserId);
        return ResponseEntity.ok(result);
    }

    /**
     * Revoke or unlink a channel identity.
     */
    @PostMapping("/identities/{identityId}/revoke")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN', 'USER', 'CANDIDATE', 'RECRUITER')")
    public ResponseEntity<ChannelIdentityDto> revokeIdentity(
            @PathVariable String identityId,
            @RequestParam(defaultValue = "Unlinked by user or authorized staff") String reason,
            Authentication authentication) {

        assertNotAuditor(authentication, "revoke channel identity");

        Long actorUserId = resolveUserId(authentication);
        String actorRole = resolveRole(authentication);

        ChannelIdentityDto result = identityService.revokeIdentity(identityId, reason, actorUserId, actorRole);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieve unified cross-channel conversation continuity timeline for a customer.
     */
    @GetMapping("/customers/{customerId}/continuity")
    @PreAuthorize("@supportSecurity.canViewIdentityResolution(#customerId)")
    public ResponseEntity<CustomerContinuitySummaryDto> getContinuitySummary(
            @PathVariable Long customerId) {
        return ResponseEntity.ok(identityService.getContinuitySummary(customerId));
    }

    /**
     * Retrieve pending identity conflicts requiring authorized staff review.
     */
    @GetMapping("/conflicts")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<IdentityConflictDto>> getPendingConflicts() {
        return ResponseEntity.ok(identityService.getPendingConflicts());
    }

    /**
     * Resolve an identity conflict. Strictly prohibited for Quality Auditors.
     */
    @PostMapping("/conflicts/{conflictId}/resolve")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<IdentityConflictDto> resolveConflict(
            @PathVariable String conflictId,
            @Valid @RequestBody ResolveConflictRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "resolve identity conflict");

        Long actorUserId = resolveUserId(authentication);
        String actorRole = resolveRole(authentication);

        IdentityConflictDto result = identityService.resolveConflict(conflictId, request, actorUserId, actorRole);
        return ResponseEntity.ok(result);
    }

    /**
     * Associate an ongoing interaction (live chat or email thread) to an existing ticket context.
     */
    @PostMapping("/conversations/associate")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> associateInteraction(
            @Valid @RequestBody AssociateInteractionRequest request,
            Authentication authentication) {

        assertNotAuditor(authentication, "associate interaction to ticket");

        Long actorUserId = resolveUserId(authentication);
        String actorRole = resolveRole(authentication);

        identityService.associateInteractionToTicket(request, actorUserId, actorRole);
        return ResponseEntity.ok().build();
    }

    /**
     * Lookup a customer by a verified channel identifier (e.g. email or chat session).
     */
    @GetMapping("/lookup")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CustomerIdentityLookupDto> lookupCustomer(
            @RequestParam ChannelType channelType,
            @RequestParam String identifier) {
        return ResponseEntity.ok(identityService.lookupCustomerByChannelIdentifier(channelType, identifier));
    }

    private void assertNotAuditor(Authentication auth, String operation) {
        if (auth != null && auth.getAuthorities() != null) {
            boolean isAuditor = auth.getAuthorities().stream().anyMatch(a ->
                    a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR") ||
                    a.getAuthority().equals("SUPPORT_QUALITY_AUDITOR"));
            if (isAuditor) {
                throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot " + operation);
            }
        }
    }

    private Long resolveUserId(Authentication auth) {
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            return up.getId();
        }
        return 1L;
    }

    private String resolveRole(Authentication auth) {
        if (auth != null && auth.getAuthorities() != null && !auth.getAuthorities().isEmpty()) {
            return auth.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_USER";
    }
}

