package com.hyrrapp.modules.support.governance.controller;

import com.hyrrapp.modules.support.governance.dto.ArchitectureDecisionRecordDto;
import com.hyrrapp.modules.support.governance.dto.ArchitectureGovernanceSummaryDto;
import com.hyrrapp.modules.support.governance.dto.GovernanceValidationReportDto;
import com.hyrrapp.modules.support.governance.dto.ModuleAcceptanceCriterionDto;
import com.hyrrapp.modules.support.governance.dto.NonFunctionalRequirementDto;
import com.hyrrapp.modules.support.governance.service.ArchitectureGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for HirrApp Architecture Governance, Architecture Decision Records (ADRs),
 * Non-Functional Requirements (NFRs), and Module Acceptance Criteria.
 */
@RestController
@RequestMapping("/api/v1/support/governance")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ArchitectureGovernanceController {

    private final ArchitectureGovernanceService governanceService;

    @GetMapping("/summary")
    public ResponseEntity<ArchitectureGovernanceSummaryDto> getGovernanceSummary() {
        return ResponseEntity.ok(governanceService.getGovernanceSummary());
    }

    @GetMapping("/adrs")
    public ResponseEntity<List<ArchitectureDecisionRecordDto>> listAdrs(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String category
    ) {
        return ResponseEntity.ok(governanceService.listAdrs(status, category));
    }

    @GetMapping("/adrs/{adrId}")
    public ResponseEntity<ArchitectureDecisionRecordDto> getAdrById(@PathVariable String adrId) {
        return ResponseEntity.ok(governanceService.getAdrById(adrId));
    }

    @GetMapping("/nfrs")
    public ResponseEntity<List<NonFunctionalRequirementDto>> listNfrs(
            @RequestParam(required = false) String qualityAttribute,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(governanceService.listNfrs(qualityAttribute, priority, status));
    }

    @GetMapping("/acceptance-criteria")
    public ResponseEntity<List<ModuleAcceptanceCriterionDto>> listAcceptanceCriteria() {
        return ResponseEntity.ok(governanceService.listAcceptanceCriteria());
    }

    @GetMapping("/validate")
    public ResponseEntity<GovernanceValidationReportDto> validateGovernance() {
        return ResponseEntity.ok(governanceService.validateGovernance());
    }
}

