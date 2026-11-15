package com.hyrrapp.modules.support.workload.controller;

import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.CapacityPlanningService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/capacity")
@RequiredArgsConstructor
public class CapacityPlanningController {

    private final CapacityPlanningService capacityPlanningService;

    @GetMapping("/overview")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<CapacityPlanningSummaryDto> getCapacityOverview(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(capacityPlanningService.getCapacityOverview(companyScope));
    }

    @GetMapping("/agents")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<AgentCapacityDetailDto>> getAgentCapacities(
            @RequestParam(required = false) String teamId,
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) Boolean overloadedOnly,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(capacityPlanningService.getAgentCapacities(teamId, departmentId, overloadedOnly, companyScope));
    }

    @GetMapping("/teams")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<TeamCapacityOverviewDto>> getTeamCapacities(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(capacityPlanningService.getTeamCapacities(departmentId, companyScope));
    }

    @GetMapping("/queues")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<QueueCapacityOverviewDto>> getQueueCapacities(
            @RequestParam(required = false) String departmentId,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(capacityPlanningService.getQueueCapacities(departmentId, companyScope));
    }

    @GetMapping("/shortages")
    @PreAuthorize("@supportSecurity.canViewCapacityAndRouting()")
    public ResponseEntity<List<QueueCapacityOverviewDto>> getCapacityShortages(
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(capacityPlanningService.getCapacityShortages(companyScope));
    }
}

