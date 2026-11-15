package com.hyrrapp.modules.support.sla.deadline.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineRecalculationRequest;
import com.hyrrapp.modules.support.sla.deadline.dto.DeadlineStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaDeadlineHistoryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.TicketSlaDeadlineDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaDeadlineCalculationService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/deadlines")
@RequiredArgsConstructor
public class SlaDeadlineController {

    private final SlaDeadlineCalculationService deadlineCalculationService;

    @GetMapping("/tickets/{ticketReference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaDeadlines()")
    public ResponseEntity<List<TicketSlaDeadlineDto>> getTicketDeadlines(
            @PathVariable String ticketReference) {
        return ResponseEntity.ok(deadlineCalculationService.getTicketDeadlines(ticketReference));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaDeadlines()")
    public ResponseEntity<List<TicketSlaDeadlineDto>> listDeadlines(
            @RequestParam(required = false) DeadlineStatus status,
            @RequestParam(required = false) SlaCommitmentType commitmentType,
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(deadlineCalculationService.listDeadlines(status, commitmentType, tenantId, page, size));
    }

    @PostMapping("/tickets/{ticketReference}/recalculate")
    @PreAuthorize("@supportSecurityEvaluator.canRecalculateSlaDeadlines()")
    public ResponseEntity<List<TicketSlaDeadlineDto>> recalculateDeadlines(
            @PathVariable String ticketReference,
            @RequestBody(required = false) DeadlineRecalculationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        String actor = principal != null ? principal.getEmail() : "SYSTEM";
        String reason = request != null && request.getReason() != null ? request.getReason() : "Manual administrative recalculation";
        String trigger = request != null && request.getTriggerEvent() != null ? request.getTriggerEvent() : "MANUAL_RECALCULATION";

        List<TicketSlaDeadlineDto> recalculated = deadlineCalculationService.recalculateDeadlinesForTicket(
                ticketReference, reason, trigger, actor);
        return ResponseEntity.ok(recalculated);
    }

    @GetMapping("/{deadlineId}/history")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaDeadlines()")
    public ResponseEntity<List<SlaDeadlineHistoryDto>> getDeadlineHistory(
            @PathVariable String deadlineId) {
        return ResponseEntity.ok(deadlineCalculationService.getDeadlineHistory(deadlineId));
    }
}

