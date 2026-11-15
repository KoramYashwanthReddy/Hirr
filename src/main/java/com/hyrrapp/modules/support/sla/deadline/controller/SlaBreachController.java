package com.hyrrapp.modules.support.sla.deadline.controller;

import com.hyrrapp.modules.support.sla.deadline.dto.BreachEvaluationSummaryDto;
import com.hyrrapp.modules.support.sla.deadline.dto.BreachStatus;
import com.hyrrapp.modules.support.sla.deadline.dto.SlaBreachRecordDto;
import com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService;
import com.hyrrapp.modules.support.sla.dto.SlaCommitmentType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/sla/breaches")
@RequiredArgsConstructor
public class SlaBreachController {

    private final SlaBreachDetectionService breachDetectionService;

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaBreaches()")
    public ResponseEntity<List<SlaBreachRecordDto>> listBreaches(
            @RequestParam(required = false) SlaCommitmentType commitmentType,
            @RequestParam(required = false) BreachStatus status,
            @RequestParam(required = false) String ticketReference,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fromTime,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant toTime,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(breachDetectionService.listBreaches(commitmentType, status, ticketReference, fromTime, toTime, page, size));
    }

    @GetMapping("/{breachId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewSlaBreaches()")
    public ResponseEntity<SlaBreachRecordDto> getBreachById(@PathVariable String breachId) {
        return breachDetectionService.getBreachById(breachId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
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
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant asOfTime) {
        Instant evalTime = asOfTime != null ? asOfTime : Instant.now();
        return ResponseEntity.ok(breachDetectionService.evaluateTicketBreaches(ticketReference, evalTime));
    }
}

