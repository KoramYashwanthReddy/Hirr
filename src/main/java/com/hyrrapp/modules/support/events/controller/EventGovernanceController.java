package com.hyrrapp.modules.support.events.controller;

import com.hyrrapp.modules.support.events.dto.*;
import com.hyrrapp.modules.support.events.service.EventGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/events")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class EventGovernanceController {

    private final EventGovernanceService eventGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<EventGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(eventGovernanceService.getSummary());
    }

    @GetMapping
    public ResponseEntity<List<EventContractDto>> getAllEvents(@RequestParam(required = false) String domain) {
        if (domain != null && !domain.isBlank()) {
            return ResponseEntity.ok(eventGovernanceService.getEventsByDomain(domain));
        }
        return ResponseEntity.ok(eventGovernanceService.getAllEvents());
    }

    @GetMapping("/{code}")
    public ResponseEntity<EventContractDto> getEventByCode(@PathVariable String code) {
        return eventGovernanceService.getEventByCode(code)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/validate")
    public ResponseEntity<EventValidationReportDto> validateEventGovernance() {
        return ResponseEntity.ok(eventGovernanceService.validateEventGovernance());
    }

    @GetMapping("/{type}/compatibility")
    public ResponseEntity<EventCompatibilityReportDto> checkEventCompatibility(@PathVariable String type) {
        return ResponseEntity.ok(eventGovernanceService.checkEventCompatibility(type));
    }
}

