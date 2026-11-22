package com.hyrrapp.modules.support.sla.deadline.controller;

import com.hyrrapp.modules.support.sla.deadline.dto.BreachEvaluationSummaryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.ticket.persistence.repository.SupportTicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/breaches")
@RequiredArgsConstructor
public class SlaBreachController {

    private final SlaBreachDetectionService breachDetectionService;
    private final SupportSecurityEvaluator securityEvaluator;
    private final SupportTicketRepository ticketRepository;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaBreaches()")
    public ResponseEntity<List<SlaBreachRecordDto>> listBreaches(
            @RequestParam(required = false) SlaCommitmentType commitmentType,
            @RequestParam(required = false) BreachStatus status,
            @RequestParam(required = false) String ticketReference,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scope = resolveScope(principal);
        if (ticketReference != null) assertTicketScope(ticketReference, scope);
        return ResponseEntity.ok(breachDetectionService.listBreachesForTenant(commitmentType, status, ticketReference,
                fromTime, toTime, page, size, "GLOBAL".equalsIgnoreCase(scope) ? null : scope));
    }

    @GetMapping("/{breachId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaBreaches()")
    public ResponseEntity<SlaBreachRecordDto> getBreachById(@PathVariable String breachId,
            @AuthenticationPrincipal UserPrincipal principal) {
        String scope = resolveScope(principal);
        return breachDetectionService.getBreachById(breachId).map(breach -> {
            assertTicketScope(breach.getTicketReference(), scope);
            return ResponseEntity.ok(breach);
        }).orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canEvaluateSlaBreaches()")
    public ResponseEntity<BreachEvaluationSummaryDto> evaluateBreaches(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant asOfTime) {
        Instant evalTime = asOfTime != null ? asOfTime : Instant.now();
        return ResponseEntity.ok(breachDetectionService.evaluateAllActiveDeadlines(evalTime));
    }

    @GetMapping("/tickets/{ticketReference}/evaluate")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaBreaches()")
    public ResponseEntity<List<SlaBreachRecordDto>> evaluateTicketBreaches(
            @PathVariable String ticketReference,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant asOfTime,
            @AuthenticationPrincipal UserPrincipal principal) {
        assertTicketScope(ticketReference, resolveScope(principal));
        Instant evalTime = asOfTime != null ? asOfTime : Instant.now();
        return ResponseEntity.ok(breachDetectionService.evaluateTicketBreaches(ticketReference, evalTime));
    }

    private String resolveScope(UserPrincipal principal) {
        if (principal == null) throw new AccessDeniedException("Authenticated support identity is required");
        String scope = securityEvaluator.resolveUserCompanyScope(principal.getId());
        if (scope == null || scope.isBlank()) throw new AccessDeniedException("Verified support tenant scope is required");
        return scope;
    }

    private void assertTicketScope(String ticketReference, String scope) {
        if ("GLOBAL".equalsIgnoreCase(scope)) return;
        var ticket = ticketRepository.findByPublicReferenceIgnoreCase(ticketReference)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (ticket.getCompanyId() == null || !scope.equalsIgnoreCase(ticket.getCompanyId())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
        }
    }
}

