package com.hyrrapp.modules.support.reply.controller;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.dto.*;
import com.hyrrapp.modules.support.reply.service.SupportSavedReplyService;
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
import java.util.Map;

/**
 * Controller for Module 39: Saved Replies, Response Templates & Contextual Communication.
 *
 * Invariant: Template retrieval and preview MUST NEVER auto-send any message or mutate ticket state.
 * All draft insertion remains under direct human agent review.
 */
@RestController
@RequestMapping("/api/v1/support/saved-replies")
public class SupportSavedReplyController {

    private final SupportSavedReplyService savedReplyService;

    public SupportSavedReplyController(SupportSavedReplyService savedReplyService) {
        this.savedReplyService = savedReplyService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN')")
    public ResponseEntity<SavedReplyPageResponse> listSavedReplies(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String visibilityScope,
            @RequestParam(required = false) String communicationContext,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SavedReplyPageResponse response = savedReplyService.getSavedReplies(
                search,
                category,
                visibilityScope,
                communicationContext,
                page,
                size,
                callerUserId,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{templateId}")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> getSavedReply(
            @PathVariable String templateId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportSavedReplyDto dto = savedReplyService.getSavedReply(
                templateId,
                callerUserId,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(dto);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> createSavedReply(
            @Valid @RequestBody CreateSavedReplyRequest request,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        String callerEmail = resolveEmail(authentication);
        String callerName = resolveDisplayName(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportSavedReplyDto created = savedReplyService.createSavedReply(
                request,
                callerUserId,
                callerEmail,
                callerName,
                isSupport,
                companyScope
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{templateId}")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> updateSavedReply(
            @PathVariable String templateId,
            @Valid @RequestBody UpdateSavedReplyRequest request,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportSavedReplyDto updated = savedReplyService.updateSavedReply(
                templateId,
                request,
                callerUserId,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{templateId}/archive")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> archiveSavedReply(
            @PathVariable String templateId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportSavedReplyDto archived = savedReplyService.archiveSavedReply(
                templateId,
                callerUserId,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(archived);
    }

    @PostMapping("/{templateId}/restore")
    @PreAuthorize("hasAnyRole('SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> restoreSavedReply(
            @PathVariable String templateId,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        boolean isSupport = isSupportStaff(authentication);

        SupportSavedReplyDto restored = savedReplyService.restoreSavedReply(
                templateId,
                callerUserId,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(restored);
    }

    @PostMapping("/{templateId}/preview")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SavedReplyPreviewResponse> previewSavedReply(
            @PathVariable String templateId,
            @RequestBody(required = false) PreviewSavedReplyRequest request,
            @RequestParam(required = false) String companyScope,
            Authentication authentication) {

        UserPrincipal principal = resolveUserPrincipal(authentication);
        boolean isSupport = isSupportStaff(authentication);

        PreviewSavedReplyRequest req = request != null ? request : PreviewSavedReplyRequest.builder().build();

        SavedReplyPreviewResponse preview = savedReplyService.previewSavedReply(
                templateId,
                req,
                principal,
                isSupport,
                companyScope
        );

        return ResponseEntity.ok(preview);
    }

    @PostMapping("/{templateId}/favorite")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<SupportSavedReplyDto> toggleFavorite(
            @PathVariable String templateId,
            Authentication authentication) {

        Long callerUserId = resolveUserId(authentication);
        if (callerUserId == null) {
            throw new AccessDeniedException("Authentication required to favorite templates");
        }

        SupportSavedReplyDto updated = savedReplyService.toggleFavorite(templateId, callerUserId);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/{templateId}/use")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Map<String, Object>> recordUsage(
            @PathVariable String templateId) {

        savedReplyService.recordTemplateUsage(templateId);
        return ResponseEntity.ok(Map.of(
                "templateId", templateId,
                "recorded", true
        ));
    }

    // --- Identity & Context Resolution Helpers ---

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
        return (email != null && email.contains("@")) ? email.substring(0, email.indexOf('@')) : "Agent";
    }

    private UserPrincipal resolveUserPrincipal(Authentication authentication) {
        Authentication auth = authentication != null ? authentication : SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal up) {
            return up;
        }
        Long userId = resolveUserId(authentication);
        String email = resolveEmail(authentication);
        String name = resolveDisplayName(authentication);
        String[] parts = name != null ? name.split(" ", 2) : new String[]{"Support", "Agent"};
        return UserPrincipal.builder()
                .id(userId != null ? userId : 0L)
                .firstName(parts[0])
                .lastName(parts.length > 1 ? parts[1] : "")
                .email(email != null ? email : "agent@hyrrapp.com")
                .authorities(auth != null && auth.getAuthorities() != null ? auth.getAuthorities() : List.of())
                .enabled(true)
                .build();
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
                    role.equals("ROLE_SYSTEM_ADMIN") ||
                    role.equals("SUPPORT_AGENT") ||
                    role.equals("SUPPORT_SUPERVISOR") ||
                    role.equals("SUPPORT_ADMIN") ||
                    role.equals("ADMIN");
        });
    }
}

