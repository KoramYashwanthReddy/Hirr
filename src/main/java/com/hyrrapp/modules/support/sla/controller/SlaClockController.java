package com.hyrrapp.modules.support.sla.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.sla.dto.ClockTransitionRequest;
import com.hyrrapp.modules.support.sla.dto.SlaClockTransitionDto;
import com.hyrrapp.modules.support.sla.dto.TicketSlaClockDto;
import com.hyrrapp.modules.support.sla.service.TicketSlaClockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/clocks")
@RequiredArgsConstructor
public class SlaClockController {

    private final TicketSlaClockService ticketSlaClockService;

    @GetMapping("/tickets/{ticketReference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<List<TicketSlaClockDto>> getTicketClocks(@PathVariable String ticketReference) {
        return ResponseEntity.ok(ticketSlaClockService.getTicketClocks(ticketReference));
    }

    @GetMapping("/{clockId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<TicketSlaClockDto> getClockById(@PathVariable String clockId) {
        return ticketSlaClockService.getClockById(clockId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/{clockId}/transition")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaClocks()")
    public ResponseEntity<TicketSlaClockDto> transitionClock(
            @PathVariable String clockId,
            @RequestBody ClockTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(ticketSlaClockService.transitionClock(clockId, request, actor));
    }

    @PostMapping("/initialize/{ticketReference}")
    @PreAuthorize("@supportSecurityEvaluator.canManageSlaClocks()")
    public ResponseEntity<List<TicketSlaClockDto>> initializeClocks(
            @PathVariable String ticketReference,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        return ResponseEntity.ok(ticketSlaClockService.initializeClocksForTicket(ticketReference, Instant.now(), actor));
    }

    @GetMapping("/{clockId}/transitions")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaPolicies()")
    public ResponseEntity<List<SlaClockTransitionDto>> getClockTransitions(@PathVariable String clockId) {
        return ResponseEntity.ok(ticketSlaClockService.getClockTransitions(clockId));
    }
}
