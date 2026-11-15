package com.hyrrapp.modules.support.discovery.controller;

import com.hyrrapp.modules.support.discovery.dto.*;
import com.hyrrapp.modules.support.discovery.service.ServiceDiscoveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/support/discovery")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ServiceDiscoveryController {

    private final ServiceDiscoveryService serviceDiscoveryService;

    @GetMapping("/summary")
    public ResponseEntity<ServiceDiscoverySummaryDto> getSummary() {
        return ResponseEntity.ok(serviceDiscoveryService.getSummary());
    }

    @GetMapping("/services")
    public ResponseEntity<List<ServiceDiscoveryNodeDto>> getAllServices() {
        return ResponseEntity.ok(serviceDiscoveryService.getAllServices());
    }

    @GetMapping("/services/{id}")
    public ResponseEntity<ServiceDiscoveryNodeDto> getServiceById(@PathVariable String id) {
        return serviceDiscoveryService.getServiceById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/relationships")
    public ResponseEntity<List<ServiceCommunicationEdgeDto>> getAllRelationships() {
        return ResponseEntity.ok(serviceDiscoveryService.getAllRelationships());
    }

    @GetMapping("/endpoints/{id}")
    public ResponseEntity<Map<String, String>> resolveEndpoint(@PathVariable String id) {
        return serviceDiscoveryService.resolveEndpoint(id)
                .map(ep -> ResponseEntity.ok(Map.of("serviceId", id, "resolvedEndpoint", ep)))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/diagnostics")
    public ResponseEntity<List<CommunicationDiagnosticDto>> getDiagnostics() {
        return ResponseEntity.ok(serviceDiscoveryService.getDiagnostics());
    }

    @GetMapping("/validate")
    public ResponseEntity<DiscoveryValidationReportDto> validateDiscoveryGovernance() {
        return ResponseEntity.ok(serviceDiscoveryService.validateDiscoveryGovernance());
    }
}

