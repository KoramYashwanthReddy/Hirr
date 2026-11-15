package com.hyrrapp.modules.support.assignment.controller;

import com.hyrrapp.modules.support.assignment.dto.*;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/tickets/{ticketReference}")
public class SupportAssignmentController {

    private final SupportAssignmentService supportAssignmentService;

    public SupportAssignmentController(SupportAssignmentService supportAssignmentService) {
        this.supportAssignmentService = supportAssignmentService;
    }

    @GetMapping("/assignment")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CurrentAssignmentDto> getCurrentAssignment(@PathVariable String ticketReference) {
        CurrentAssignmentDto assignment = supportAssignmentService.getCurrentAssignment(ticketReference);
        return ResponseEntity.ok(assignment);
    }

    @PutMapping("/assignment")
    @PreAuthorize("@supportSecurity.canAssignTicket(#ticketReference)")
    public ResponseEntity<CurrentAssignmentDto> assignTicket(
            @PathVariable String ticketReference,
            @Valid @RequestBody AssignTicketRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        String actorEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        CurrentAssignmentDto updated = supportAssignmentService.assignTicket(ticketReference, request, actorId, actorEmail);
        return ResponseEntity.ok(updated);
    }

    @DeleteMapping("/assignment")
    @PreAuthorize("hasAnyRole('SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ESCALATION_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<CurrentAssignmentDto> unassignTicket(
            @PathVariable String ticketReference,
            @Valid @RequestBody UnassignTicketRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        String actorEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "lead@hyrrapp.com";
        CurrentAssignmentDto updated = supportAssignmentService.unassignTicket(ticketReference, request, actorId, actorEmail);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/transfer")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN') || hasRole('ESCALATION_MANAGER')")
    public ResponseEntity<CurrentAssignmentDto> transferTicket(
            @PathVariable String ticketReference,
            @Valid @RequestBody TransferTicketRequest request,
            Authentication authentication) {
        Long actorId = 100L;
        String actorEmail = authentication != null && authentication.getName() != null ? authentication.getName() : "agent@hyrrapp.com";
        CurrentAssignmentDto updated = supportAssignmentService.transferTicket(ticketReference, request, actorId, actorEmail);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/ownership-history")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SPECIALIST', 'SUPPORT_LEAD', 'SUPPORT_TEAM_LEAD', 'SUPPORT_MANAGER', 'SUPPORT_ADMIN', 'ESCALATION_MANAGER', 'SUPPORT_AUDITOR', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<List<TicketOwnershipRecordDto>> getOwnershipHistory(@PathVariable String ticketReference) {
        List<TicketOwnershipRecordDto> history = supportAssignmentService.getOwnershipHistory(ticketReference);
        return ResponseEntity.ok(history);
    }
}

