package com.hyrrapp.modules.support.escalation.controller;

import com.hyrrapp.modules.support.escalation.dto.EscalationHistoryDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationInstanceDto;
import com.hyrrapp.modules.support.escalation.dto.EscalationState;
import com.hyrrapp.modules.support.escalation.dto.TriggerEscalationRequest;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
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
@RequestMapping("/api/v1/support/escalations")
@RequiredArgsConstructor
public class EscalationExecutionController {

    private final EscalationExecutionService escalationExecutionService;

    @GetMapping("/instances")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations()")
    public ResponseEntity<List<EscalationInstanceDto>> listEscalations(
            @RequestParam(required = false) EscalationState status,
            @RequestParam(required = false) String ticketReference,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(escalationExecutionService.listEscalations(status, ticketReference, page, size));
    }

    @GetMapping("/instances/{escalationId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations()")
    public ResponseEntity<EscalationInstanceDto> getEscalation(@PathVariable String escalationId) {
        return escalationExecutionService.getEscalationById(escalationId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/tickets/{ticketReference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations()")
    public ResponseEntity<List<EscalationInstanceDto>> getTicketEscalations(@PathVariable String ticketReference) {
        return ResponseEntity.ok(escalationExecutionService.getEscalationsForTicket(ticketReference));
    }

    @GetMapping("/{escalationId}/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewEscalations()")
    public ResponseEntity<List<EscalationHistoryDto>> getEscalationHistory(@PathVariable String escalationId) {
        return ResponseEntity.ok(escalationExecutionService.getEscalationHistory(escalationId));
    }

    @PostMapping("/trigger")
    @PreAuthorize("@supportSecurityEvaluator.canTriggerEscalation()")
    public ResponseEntity<EscalationInstanceDto> triggerEscalation(
            @Valid @RequestBody TriggerEscalationRequest request,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "USER";
        String actorRole = authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()
                ? authentication.getAuthorities().iterator().next().getAuthority() : "STAFF";
        EscalationInstanceDto instance = escalationExecutionService.triggerEscalation(request, actor, actorRole);
        return ResponseEntity.status(HttpStatus.CREATED).body(instance);
    }

    @PostMapping("/{escalationId}/acknowledge")
    @PreAuthorize("@supportSecurityEvaluator.canAcknowledgeEscalation()")
    public ResponseEntity<EscalationInstanceDto> acknowledgeEscalation(
            @PathVariable String escalationId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "USER";
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(escalationExecutionService.acknowledgeEscalation(escalationId, actor, reason));
    }

    @PostMapping("/{escalationId}/advance")
    @PreAuthorize("@supportSecurityEvaluator.canAdvanceEscalation()")
    public ResponseEntity<EscalationInstanceDto> advanceEscalation(
            @PathVariable String escalationId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "USER";
        String actorRole = authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()
                ? authentication.getAuthorities().iterator().next().getAuthority() : "MANAGER";
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(escalationExecutionService.advanceEscalation(escalationId, actor, actorRole, reason));
    }

    @PostMapping("/{escalationId}/retry")
    @PreAuthorize("@supportSecurityEvaluator.canAdvanceEscalation()")
    public ResponseEntity<EscalationInstanceDto> retryEscalation(
            @PathVariable String escalationId,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "USER";
        String actorRole = authentication != null && authentication.getAuthorities() != null && !authentication.getAuthorities().isEmpty()
                ? authentication.getAuthorities().iterator().next().getAuthority() : "MANAGER";
        return ResponseEntity.ok(escalationExecutionService.retryEscalation(escalationId, actor, actorRole));
    }

    @PostMapping("/{escalationId}/cancel")
    @PreAuthorize("@supportSecurityEvaluator.canCancelEscalation()")
    public ResponseEntity<EscalationInstanceDto> cancelEscalation(
            @PathVariable String escalationId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String actor = authentication != null ? authentication.getName() : "USER";
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(escalationExecutionService.cancelEscalation(escalationId, actor, reason));
    }
}

