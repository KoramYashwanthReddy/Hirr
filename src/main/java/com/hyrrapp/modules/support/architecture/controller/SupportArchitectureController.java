package com.hyrrapp.modules.support.architecture.controller;

import com.hyrrapp.modules.support.architecture.dto.ArchitectureValidationReportDto;
import com.hyrrapp.modules.support.architecture.dto.BoundedContextDto;
import com.hyrrapp.modules.support.architecture.dto.CandidateServiceDto;
import com.hyrrapp.modules.support.architecture.dto.DataOwnershipItemDto;
import com.hyrrapp.modules.support.architecture.dto.DomainEventDefinitionDto;
import com.hyrrapp.modules.support.architecture.dto.SupportArchitectureOverviewDto;
import com.hyrrapp.modules.support.architecture.service.SupportArchitectureService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller providing programmatic access to the HirrApp Enterprise Support
 * Microservices Architecture, Bounded Contexts, Candidate Services, and Event Catalogs.
 */
@RestController
@RequestMapping("/api/v1/support/architecture")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class SupportArchitectureController {

    private final SupportArchitectureService architectureService;

    @GetMapping("/overview")
    public ResponseEntity<SupportArchitectureOverviewDto> getOverview() {
        return ResponseEntity.ok(architectureService.getArchitectureOverview());
    }

    @GetMapping("/contexts")
    public ResponseEntity<List<BoundedContextDto>> listBoundedContexts() {
        return ResponseEntity.ok(architectureService.listBoundedContexts());
    }

    @GetMapping("/contexts/{contextId}")
    public ResponseEntity<BoundedContextDto> getBoundedContext(@PathVariable String contextId) {
        return ResponseEntity.ok(architectureService.getBoundedContextById(contextId));
    }

    @GetMapping("/services")
    public ResponseEntity<List<CandidateServiceDto>> listCandidateServices() {
        return ResponseEntity.ok(architectureService.listCandidateServices());
    }

    @GetMapping("/events")
    public ResponseEntity<List<DomainEventDefinitionDto>> listDomainEvents() {
        return ResponseEntity.ok(architectureService.listDomainEvents());
    }

    @GetMapping("/data-ownership")
    public ResponseEntity<List<DataOwnershipItemDto>> listDataOwnership() {
        return ResponseEntity.ok(architectureService.listDataOwnership());
    }

    @GetMapping("/validate")
    public ResponseEntity<ArchitectureValidationReportDto> validateArchitecture() {
        return ResponseEntity.ok(architectureService.validateArchitecture());
    }
}

