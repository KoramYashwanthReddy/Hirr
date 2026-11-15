package com.hyrrapp.modules.support.sla.compliance.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.sla.compliance.investigation.dto.*;
import com.hyrrapp.modules.support.sla.compliance.service.BreachInvestigationService;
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
@RequestMapping("/api/v1/support/sla/investigations")
@RequiredArgsConstructor
public class BreachInvestigationController {

    private final BreachInvestigationService investigationService;
    private final SupportSecurityEvaluator securityEvaluator;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewBreachInvestigations()")
    public ResponseEntity<List<BreachInvestigationDto>> listInvestigations(
            @RequestParam(required = false) InvestigationStatus status,
            @RequestParam(required = false) BreachCauseClassification cause,
            @RequestParam(required = false) String ticketReference,
            @RequestParam(required = false) String companyId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(investigationService.listInvestigations(status, cause, ticketReference, companyId, page, size, callerScope));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> getInvestigation(
            @PathVariable String id,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return investigationService.getInvestigationById(id, callerScope)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/by-breach/{breachId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> getInvestigationByBreach(
            @PathVariable String breachId,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return investigationService.getInvestigationByBreachId(breachId, callerScope)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewBreachInvestigations()")
    public ResponseEntity<List<InvestigationHistoryDto>> getInvestigationHistory(
            @PathVariable String id,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        return ResponseEntity.ok(investigationService.getInvestigationHistory(id, callerScope));
    }

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> createInvestigation(
            @Valid @RequestBody CreateInvestigationRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        BreachInvestigationDto dto = investigationService.createInvestigation(request, userId, userName, role, callerScope);
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PutMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> updateInvestigation(
            @PathVariable String id,
            @Valid @RequestBody UpdateInvestigationRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(investigationService.updateInvestigation(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/assign")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> assignInvestigator(
            @PathVariable String id,
            @Valid @RequestBody AssignInvestigatorRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(investigationService.assignInvestigator(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/status")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> transitionStatus(
            @PathVariable String id,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        InvestigationStatus targetStatus = InvestigationStatus.valueOf(body.get("status"));
        String reason = body.get("reason");
        return ResponseEntity.ok(investigationService.transitionStatus(id, targetStatus, reason, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("@supportSecurityEvaluator.canReviewBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> reviewInvestigation(
            @PathVariable String id,
            @Valid @RequestBody ReviewInvestigationRequest request,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "REVIEWER";
        String role = extractRole(authentication);
        return ResponseEntity.ok(investigationService.reviewInvestigation(id, request, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> completeInvestigation(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        String notes = body != null ? body.get("notes") : "Completed";
        return ResponseEntity.ok(investigationService.completeInvestigation(id, notes, userId, userName, role, callerScope));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canManageBreachInvestigations()")
    public ResponseEntity<BreachInvestigationDto> cancelInvestigation(
            @PathVariable String id,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String callerScope = resolveCallerScope(authentication);
        Long userId = extractUserId(authentication);
        String userName = authentication != null ? authentication.getName() : "USER";
        String role = extractRole(authentication);
        String reason = body != null ? body.get("reason") : "Cancelled";
        return ResponseEntity.ok(investigationService.cancelInvestigation(id, reason, userId, userName, role, callerScope));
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

