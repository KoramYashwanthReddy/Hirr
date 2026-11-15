package com.hyrrapp.modules.support.queue.controller;

import com.hyrrapp.modules.support.queue.dto.CreateRoutingRuleRequest;
import com.hyrrapp.modules.support.queue.dto.ManualRerouteRequest;
import com.hyrrapp.modules.support.queue.dto.RoutingDecisionDto;
import com.hyrrapp.modules.support.queue.dto.RoutingRuleDto;
import com.hyrrapp.modules.support.queue.dto.UpdateRoutingRuleRequest;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support")
public class SupportRoutingController {

    private final SupportRoutingService supportRoutingService;

    public SupportRoutingController(SupportRoutingService supportRoutingService) {
        this.supportRoutingService = supportRoutingService;
    }

    @GetMapping("/routing-rules")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<RoutingRuleDto>> getAllRules(
            @RequestParam(required = false) String companyId,
            @RequestParam(required = false, defaultValue = "false") Boolean enabledOnly) {
        List<RoutingRuleDto> rules = supportRoutingService.getAllRules(companyId, enabledOnly);
        return ResponseEntity.ok(rules);
    }

    @GetMapping("/routing-rules/{ruleId}")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<RoutingRuleDto> getRuleById(@PathVariable String ruleId) {
        return supportRoutingService.getRuleById(ruleId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/routing-rules")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<RoutingRuleDto> createRule(
            @Valid @RequestBody CreateRoutingRuleRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        RoutingRuleDto created = supportRoutingService.createRule(request, actorId);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/routing-rules/{ruleId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<RoutingRuleDto> updateRule(
            @PathVariable String ruleId,
            @Valid @RequestBody UpdateRoutingRuleRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        RoutingRuleDto updated = supportRoutingService.updateRule(ruleId, request, actorId);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/routing-rules/{ruleId}")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<Void> disableRule(
            @PathVariable String ruleId,
            Authentication authentication) {
        Long actorId = 100L;
        supportRoutingService.deleteOrDisableRule(ruleId, actorId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tickets/{ticketReference}/reroute")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<RoutingDecisionDto> rerouteTicket(
            @PathVariable String ticketReference,
            @Valid @RequestBody ManualRerouteRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        String actorEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        RoutingDecisionDto decision = supportRoutingService.manualRerouteTicket(ticketReference, request, actorId, actorEmail);
        return ResponseEntity.ok(decision);
    }

    @GetMapping("/tickets/{ticketReference}/routing-history")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<RoutingDecisionDto>> getTicketRoutingHistory(
            @PathVariable String ticketReference) {
        List<RoutingDecisionDto> history = supportRoutingService.getTicketRoutingHistory(ticketReference);
        return ResponseEntity.ok(history);
    }
}

