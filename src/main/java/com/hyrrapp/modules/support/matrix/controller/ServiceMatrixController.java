package com.hyrrapp.modules.support.matrix.controller;

import com.hyrrapp.modules.support.matrix.dto.InteractionContractDto;
import com.hyrrapp.modules.support.matrix.dto.MasterServiceInventoryDto;
import com.hyrrapp.modules.support.matrix.dto.MatrixValidationReportDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceDependencyDto;
import com.hyrrapp.modules.support.matrix.dto.ServiceResponsibilityDto;
import com.hyrrapp.modules.support.matrix.service.ServiceMatrixService;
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
 * REST controller providing programmatic access to the HirrApp Service Responsibility,
 * Dependency & Ownership Matrix.
 */
@RestController
@RequestMapping("/api/v1/support/matrix")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ServiceMatrixController {

    private final ServiceMatrixService matrixService;

    @GetMapping("/inventory")
    public ResponseEntity<MasterServiceInventoryDto> getMasterInventory() {
        return ResponseEntity.ok(matrixService.getMasterInventory());
    }

    @GetMapping("/services")
    public ResponseEntity<List<ServiceResponsibilityDto>> listServices(
            @RequestParam(required = false) String classification,
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(matrixService.listServices(classification, status));
    }

    @GetMapping("/services/{serviceId}")
    public ResponseEntity<ServiceResponsibilityDto> getServiceById(@PathVariable String serviceId) {
        return ResponseEntity.ok(matrixService.getServiceById(serviceId));
    }

    @GetMapping("/dependencies")
    public ResponseEntity<List<ServiceDependencyDto>> listDependencies(
            @RequestParam(required = false) String sourceService,
            @RequestParam(required = false) String targetService
    ) {
        return ResponseEntity.ok(matrixService.listDependencies(sourceService, targetService));
    }

    @GetMapping("/contracts")
    public ResponseEntity<List<InteractionContractDto>> listContracts() {
        return ResponseEntity.ok(matrixService.listContracts());
    }

    @GetMapping("/validate")
    public ResponseEntity<MatrixValidationReportDto> validateMatrix() {
        return ResponseEntity.ok(matrixService.validateMatrix());
    }
}

