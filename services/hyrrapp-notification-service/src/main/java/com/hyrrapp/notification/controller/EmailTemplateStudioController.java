package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.notification.dto.EmailStudioDraftRequest;
import com.hyrrapp.notification.dto.EmailStudioPublishRequest;
import com.hyrrapp.notification.dto.EmailStudioTestSendRequest;
import com.hyrrapp.notification.entity.EmailStudioAuditEvent;
import com.hyrrapp.notification.entity.EmailTemplateStudioStatus;
import com.hyrrapp.notification.security.NotificationPrincipal;
import com.hyrrapp.notification.service.EmailTemplateStudioService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Module 19: Super Admin Email Template Studio REST API.
 * Enforces strict platform-level Super Admin authorization, distinguishing read-only inspection
 * from mutating operations (draft creation/editing, publication, rollback, and controlled test sending).
 */
@Slf4j
@RestController
@RequestMapping({"/api/admin/email-template-studio", "/api/v1/admin/email-template-studio"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPERADMIN', 'SUPER_ADMIN', 'ADMIN_READONLY', 'AUDITOR', 'INTERNAL_SERVICE', 'ADMIN')")
public class EmailTemplateStudioController {

    private final EmailTemplateStudioService studioService;

    @GetMapping("/templates")
    public ResponseEntity<ApiResponse<PageResponse<Map<String, Object>>>> listTemplates(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String family,
            @RequestParam(required = false) String locale,
            @RequestParam(required = false) EmailTemplateStudioStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        ActorContext actor = requireStudioReadAccess(authentication);
        log.debug("Super Admin studio list templates requested by {}", actor.actorId());
        PageResponse<Map<String, Object>> pageResult = studioService.listTemplates(
                search, family, locale, status, page, size);
        return ResponseEntity.ok(ApiResponse.success("Email studio templates retrieved successfully", pageResult));
    }

    @GetMapping("/templates/{templateKey}/locales/{locale}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTemplateDetail(
            @PathVariable String templateKey,
            @PathVariable String locale,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        Map<String, Object> detail = studioService.getTemplateDetail(templateKey, locale);
        return ResponseEntity.ok(ApiResponse.success("Email studio template details retrieved", detail));
    }

    @GetMapping("/templates/{templateKey}/locales/{locale}/versions")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getVersionHistory(
            @PathVariable String templateKey,
            @PathVariable String locale,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        List<Map<String, Object>> history = studioService.getVersionHistory(templateKey, locale);
        return ResponseEntity.ok(ApiResponse.success("Template version history retrieved", history));
    }

    @GetMapping("/templates/{templateKey}/locales/{locale}/versions/{versionNumber}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getVersionDetail(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @PathVariable int versionNumber,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        Map<String, Object> version = studioService.getVersionDetail(templateKey, locale, versionNumber);
        return ResponseEntity.ok(ApiResponse.success("Template version detail retrieved", version));
    }

    @GetMapping("/templates/{templateKey}/locales/{locale}/compare")
    public ResponseEntity<ApiResponse<Map<String, Object>>> compareVersions(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @RequestParam int baseVersion,
            @RequestParam int targetVersion,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        Map<String, Object> comparison = studioService.compareVersions(templateKey, locale, baseVersion, targetVersion);
        return ResponseEntity.ok(ApiResponse.success("Template version comparison computed safely", comparison));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/validate")
    public ResponseEntity<ApiResponse<Map<String, Object>>> validateDraft(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @RequestBody EmailStudioDraftRequest request,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        Map<String, Object> validation = studioService.validateDraft(templateKey, locale, request);
        return ResponseEntity.ok(ApiResponse.success("Template draft validated against Module 18 contracts", validation));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/preview")
    public ResponseEntity<ApiResponse<Map<String, Object>>> previewTemplate(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @RequestParam(required = false) Integer versionNumber,
            @RequestBody(required = false) EmailStudioDraftRequest draftOverride,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        Map<String, Object> preview = studioService.previewStudioTemplate(templateKey, locale, versionNumber, draftOverride);
        return ResponseEntity.ok(ApiResponse.success(
                "Template preview rendered via Module 18 with zero delivery or state side effects", preview));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/drafts")
    public ResponseEntity<ApiResponse<Map<String, Object>>> createDraftVersion(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @Valid @RequestBody EmailStudioDraftRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        ActorContext actor = requireStudioWriteAccess(authentication, "save template drafts");
        String correlationId = resolveCorrelationId(servletRequest);
        Map<String, Object> saved = studioService.saveDraft(
                templateKey, locale, request, actor.actorId(), actor.role(), correlationId);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Immutable template draft version saved without altering active version", saved));
    }

    @PutMapping("/templates/{templateKey}/locales/{locale}/drafts")
    public ResponseEntity<ApiResponse<Map<String, Object>>> updateDraftVersion(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @Valid @RequestBody EmailStudioDraftRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        ActorContext actor = requireStudioWriteAccess(authentication, "update template drafts");
        String correlationId = resolveCorrelationId(servletRequest);
        Map<String, Object> saved = studioService.saveDraft(
                templateKey, locale, request, actor.actorId(), actor.role(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("New immutable template draft version recorded", saved));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/publish")
    public ResponseEntity<ApiResponse<Map<String, Object>>> publishTemplateVersion(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @Valid @RequestBody EmailStudioPublishRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        ActorContext actor = requireStudioWriteAccess(authentication, "publish template versions");
        String correlationId = resolveCorrelationId(servletRequest);
        Map<String, Object> published = studioService.publishVersion(
                templateKey, locale, request, actor.actorId(), actor.role(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Template version published atomically", published));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/rollback/{targetVersion}")
    public ResponseEntity<ApiResponse<Map<String, Object>>> rollbackTemplateVersion(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @PathVariable int targetVersion,
            @Valid @RequestBody EmailStudioPublishRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        ActorContext actor = requireStudioWriteAccess(authentication, "roll back template versions");
        String correlationId = resolveCorrelationId(servletRequest);
        Map<String, Object> rolledBack = studioService.rollbackToVersion(
                templateKey, locale, targetVersion, request, actor.actorId(), actor.role(), correlationId);
        return ResponseEntity.ok(ApiResponse.success(
                "Template rolled back to historical version v" + targetVersion + " via new auditable activation", rolledBack));
    }

    @PostMapping("/templates/{templateKey}/locales/{locale}/test-send")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendTestEmail(
            @PathVariable String templateKey,
            @PathVariable String locale,
            @Valid @RequestBody EmailStudioTestSendRequest request,
            Authentication authentication,
            HttpServletRequest servletRequest) {
        ActorContext actor = requireStudioWriteAccess(authentication, "request test email sends");
        String correlationId = resolveCorrelationId(servletRequest);
        Map<String, Object> outcome = studioService.sendTestEmail(
                templateKey, locale, request, actor.actorId(), actor.role(), correlationId);
        return ResponseEntity.ok(ApiResponse.success("Controlled test-send request processed", outcome));
    }

    @GetMapping("/audit-events")
    public ResponseEntity<ApiResponse<List<EmailStudioAuditEvent>>> getAuditEvents(
            @RequestParam(required = false) String templateKey,
            @RequestParam(required = false) String locale,
            Authentication authentication) {
        requireStudioReadAccess(authentication);
        List<EmailStudioAuditEvent> events = studioService.getAuditHistory(templateKey, locale);
        return ResponseEntity.ok(ApiResponse.success("Email Template Studio audit history retrieved", events));
    }

    @GetMapping("/test-send-posture")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getTestSendPosture(Authentication authentication) {
        requireStudioReadAccess(authentication);
        return ResponseEntity.ok(ApiResponse.success(
                "Test-send delivery posture retrieved", studioService.getTestSendCapabilityPosture()));
    }

    private record ActorContext(String actorId, String role, boolean canMutate) {
    }

    private ActorContext requireStudioReadAccess(Authentication authentication) {
        ActorContext actor = extractActor(authentication);
        String r = actor.role().toUpperCase(Locale.ROOT);
        if (r.contains("COMPANY_ADMIN") && !r.contains("SUPERADMIN") && !r.contains("SUPER_ADMIN")) {
            throw new AccessDeniedException(
                    "Access denied: COMPANY_ADMIN cannot access global Super Admin Email Template Studio");
        }
        boolean allowedRead = r.contains("SUPERADMIN")
                || r.contains("SUPER_ADMIN")
                || r.contains("ADMIN_READONLY")
                || r.contains("AUDITOR")
                || r.contains("INTERNAL_SERVICE")
                || (r.contains("ADMIN") && !r.contains("COMPANY_ADMIN"));
        if (!allowedRead) {
            throw new AccessDeniedException(
                    "Access denied: platform Super Admin role is required to view Email Template Studio");
        }
        return actor;
    }

    private ActorContext requireStudioWriteAccess(Authentication authentication, String operationDescription) {
        ActorContext actor = requireStudioReadAccess(authentication);
        if (!actor.canMutate()) {
            throw new AccessDeniedException(
                    "Access denied: read-only administrator role '" + actor.role() + "' is not permitted to " + operationDescription);
        }
        return actor;
    }

    private ActorContext extractActor(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof NotificationPrincipal principal) {
            String role = principal.getRole() != null ? principal.getRole() : "";
            String upper = role.toUpperCase(Locale.ROOT);
            boolean canMutate = (upper.contains("SUPERADMIN")
                    || upper.contains("SUPER_ADMIN")
                    || upper.contains("INTERNAL_SERVICE")
                    || (upper.contains("ADMIN") && !upper.contains("COMPANY_ADMIN")))
                    && !upper.contains("READONLY")
                    && !upper.contains("AUDITOR");
            String idStr = principal.getId() != null ? String.valueOf(principal.getId()) : principal.getUsername();
            return new ActorContext(idStr, role, canMutate);
        }
        if (authentication != null) {
            String authorities = authentication.getAuthorities().toString().toUpperCase(Locale.ROOT);
            boolean canMutate = (authorities.contains("SUPERADMIN")
                    || authorities.contains("SUPER_ADMIN")
                    || authorities.contains("INTERNAL_SERVICE"))
                    && !authorities.contains("READONLY")
                    && !authorities.contains("AUDITOR");
            return new ActorContext(authentication.getName(), authorities, canMutate);
        }
        throw new AccessDeniedException("Authentication is required");
    }

    private String resolveCorrelationId(HttpServletRequest request) {
        if (request != null) {
            String header = request.getHeader("X-Correlation-Id");
            if (!StringUtils.hasText(header)) {
                header = request.getHeader("X-Correlation-ID");
            }
            if (StringUtils.hasText(header)) {
                return header.trim();
            }
        }
        return "studio-" + UUID.randomUUID();
    }
}

