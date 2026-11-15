package com.hyrrapp.modules.support.sla.compliance.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.sla.compliance.action.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.CorrectiveActionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/corrective-actions")
@RequiredArgsConstructor
public class CorrectiveActionController {

    private final CorrectiveActionService correctiveActionService;
    private final SupportSecurityEvaluator securityEvaluator;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewCorrectiveActions()")
    public ResponseEntity<List<CorrectiveActionDto>> listActions(
            @RequestParam(required = false) CorrectiveActionStatus status,
            @RequestParam(required = false) CorrectiveActionPriority priority,
            @RequestParam(required = false) CorrectiveActionCategory category,
            @RequestParam(required = false) Long ownerUserId,
            @RequestParam(required = false) String investigationId,
            @RequestParam(required = false) Boolean overdueOnly,
            @RequestParam(required = false) String companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(correctiveActionService.listActions(status, priority, category, ownerUserId, investigationId, overdueOnly, companyId, page, size, callerScope));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> getAction(
            @PathVariable String id,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return correctiveActionService.getActionById(id, callerScope)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/by-investigation/{investigationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewCorrectiveActions()")
    public ResponseEntity<List<CorrectiveActionDto>> getActionsForInvestigation(
            @PathVariable String investigationId,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(correctiveActionService.getActionsForInvestigation(investigationId, callerScope));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewCorrectiveActions()")
    public ResponseEntity<List<CorrectiveActionHistoryDto>> getActionHistory(
            @PathVariable String id,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(correctiveActionService.getActionHistory(id, callerScope));
    }

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> createAction(
            @Valid @RequestBody CreateCorrectiveActionRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        CorrectiveActionDto dto = correctiveActionService.createAction(request, userId, userName, role, callerScope);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> updateAction(
            @PathVariable String id,
            @Valid @RequestBody UpdateCorrectiveActionRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(correctiveActionService.updateAction(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/progress")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> updateProgress(
            @PathVariable String id,
            @Valid @RequestBody ActionProgressUpdateRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(correctiveActionService.updateProgress(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> completeAction(
            @PathVariable String id,
            @Valid @RequestBody ActionCompletionRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(correctiveActionService.completeAction(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/verify")
    @PreAuthorize("@supportSecurityEvaluator.canVerifyCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> verifyAction(
            @PathVariable String id,
            @Valid @RequestBody ActionVerificationRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "VERIFIER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(correctiveActionService.verifyAction(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/reopen")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> reopenAction(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        String reason = body != null ? body.get("reason") : "Reopened";
        return ResponseEntity.ok(correctiveActionService.reopenAction(id, reason, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canManageCorrectiveActions()")
    public ResponseEntity<CorrectiveActionDto> cancelAction(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        String reason = body != null ? body.get("reason") : "Cancelled";
        return ResponseEntity.ok(correctiveActionService.cancelAction(id, reason, userId, userName, role, callerScope));
    }

    private String resolveCallerScope(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            if (securityEvaluator != null) {
                return securityEvaluator.resolveUserCompanyScope(p.getId());
            }
        }
        return "GLOBAL";
    }

    private Long extractUserId(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof UserPrincipal p) {
            return p.getId();
        }
        return 1L;
    }

    private String extractRole(Authentication authentication) {
        if (authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()) {
            return authentication.getAuthorities().iterator().next().getAuthority();
        }
        return "ROLE_SUPPORT_AGENT";
    }
}

