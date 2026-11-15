package com.hyrrapp.modules.support.persistence.controller;

import com.hyrrapp.modules.support.persistence.dto.*;
import com.hyrrapp.modules.support.persistence.service.PersistenceGovernanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/persistence")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class PersistenceGovernanceController {

    private final PersistenceGovernanceService persistenceGovernanceService;

    @GetMapping("/summary")
    public ResponseEntity<PersistenceGovernanceSummaryDto> getSummary() {
        return ResponseEntity.ok(persistenceGovernanceService.getSummary());
    }

    @GetMapping("/domains")
    public ResponseEntity<List<PersistenceDomainDto>> getAllDomains(@RequestParam(required = false) String isolation) {
        if (isolation != null && !isolation.isBlank()) {
            return ResponseEntity.ok(persistenceGovernanceService.getDomainsByIsolation(isolation));
        }
        return ResponseEntity.ok(persistenceGovernanceService.getAllDomains());
    }

    @GetMapping("/domains/{id}")
    public ResponseEntity<PersistenceDomainDto> getDomainById(@PathVariable String id) {
        return persistenceGovernanceService.getDomainById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/dependencies")
    public ResponseEntity<List<CrossDomainDependencyDto>> getCrossDomainDependencies() {
        return ResponseEntity.ok(persistenceGovernanceService.getCrossDomainDependencies());
    }

    @GetMapping("/validate")
    public ResponseEntity<PersistenceValidationReportDto> validatePersistenceGovernance() {
        return ResponseEntity.ok(persistenceGovernanceService.validatePersistenceGovernance());
    }
}

