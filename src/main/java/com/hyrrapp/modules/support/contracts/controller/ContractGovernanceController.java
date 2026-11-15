package com.hyrrapp.modules.support.contracts.controller;

import com.hyrrapp.modules.support.contracts.dto.*;
import com.hyrrapp.modules.support.contracts.service.ContractGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/contracts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ContractGovernanceController {

    private final ContractGovernanceService contractGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<ContractGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(contractGovernanceService.getSummary());
    }

    @GetMapping
    public ResponseEntity<List<ApiContractDto>> getAllContracts(@RequestParam(required = false) String classification) {
        if (classification != null && !classification.isBlank()) {
            return ResponseEntity.ok(contractGovernanceService.getContractsByClassification(classification));
        }
        return ResponseEntity.ok(contractGovernanceService.getAllContracts());
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiContractDto> getContractById(@PathVariable String id) {
        return contractGovernanceService.getContractById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/validate")
    public ResponseEntity<ContractValidationReportDto> validateContractGovernance() {
        return ResponseEntity.ok(contractGovernanceService.validateContractGovernance());
    }

    @GetMapping("/{id}/compatibility")
    public ResponseEntity<ContractCompatibilityCheckDto> checkCompatibility(@PathVariable String id) {
        return ResponseEntity.ok(contractGovernanceService.checkCompatibility(id));
    }
}

