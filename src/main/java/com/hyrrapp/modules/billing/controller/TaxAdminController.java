package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.billing.dto.tax.*;
import com.hyrrapp.modules.billing.entity.TaxRuleStatus;
import com.hyrrapp.modules.billing.tax.service.TaxConfigurationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/billing/admin/tax")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SYSTEM_ADMIN', 'SUPER_ADMIN')")
public class TaxAdminController {

    private final TaxConfigurationService taxConfigurationService;

    @GetMapping("/jurisdictions")
    public ResponseEntity<ApiResponse<List<TaxJurisdictionDto>>> listJurisdictions() {
        List<TaxJurisdictionDto> list = taxConfigurationService.listJurisdictions();
        return ResponseEntity.ok(ApiResponse.success("Jurisdictions retrieved successfully", list));
    }

    @GetMapping("/jurisdictions/{code}")
    public ResponseEntity<ApiResponse<TaxJurisdictionDto>> getJurisdiction(@PathVariable String code) {
        TaxJurisdictionDto dto = taxConfigurationService.getJurisdiction(code);
        return ResponseEntity.ok(ApiResponse.success("Jurisdiction retrieved successfully", dto));
    }

    @PostMapping("/jurisdictions")
    public ResponseEntity<ApiResponse<TaxJurisdictionDto>> createJurisdiction(
            @Valid @RequestBody TaxJurisdictionDto dto,
            Authentication auth) {
        TaxJurisdictionDto created = taxConfigurationService.createJurisdiction(dto, auth);
        return ResponseEntity.ok(ApiResponse.success("Jurisdiction created successfully", created));
    }

    @PutMapping("/jurisdictions/{id}")
    public ResponseEntity<ApiResponse<TaxJurisdictionDto>> updateJurisdiction(
            @PathVariable Long id,
            @Valid @RequestBody TaxJurisdictionDto dto,
            Authentication auth) {
        TaxJurisdictionDto updated = taxConfigurationService.updateJurisdiction(id, dto, auth);
        return ResponseEntity.ok(ApiResponse.success("Jurisdiction updated successfully", updated));
    }

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<TaxRuleResponseDto>>> listRules(
            @RequestParam(required = false) String jurisdictionCode,
            @RequestParam(required = false) TaxRuleStatus status) {
        List<TaxRuleResponseDto> list = taxConfigurationService.listRules(jurisdictionCode, status);
        return ResponseEntity.ok(ApiResponse.success("Tax rules retrieved successfully", list));
    }

    @GetMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<TaxRuleResponseDto>> getRule(@PathVariable Long id) {
        TaxRuleResponseDto dto = taxConfigurationService.getRule(id);
        return ResponseEntity.ok(ApiResponse.success("Tax rule retrieved successfully", dto));
    }

    @PostMapping("/rules")
    public ResponseEntity<ApiResponse<TaxRuleResponseDto>> createRule(
            @Valid @RequestBody TaxRuleRequestDto request,
            Authentication auth) {
        TaxRuleResponseDto created = taxConfigurationService.createRule(request, auth);
        return ResponseEntity.ok(ApiResponse.success("Draft tax rule created successfully", created));
    }

    @PostMapping("/rules/{id}/publish")
    public ResponseEntity<ApiResponse<TaxRuleResponseDto>> publishRule(
            @PathVariable Long id,
            Authentication auth) {
        TaxRuleResponseDto published = taxConfigurationService.publishRule(id, auth);
        return ResponseEntity.ok(ApiResponse.success("Tax rule published successfully", published));
    }

    @PostMapping("/rules/{id}/retire")
    public ResponseEntity<ApiResponse<TaxRuleResponseDto>> retireRule(
            @PathVariable Long id,
            Authentication auth) {
        TaxRuleResponseDto retired = taxConfigurationService.retireRule(id, auth);
        return ResponseEntity.ok(ApiResponse.success("Tax rule retired successfully", retired));
    }

    @PostMapping("/simulate")
    public ResponseEntity<ApiResponse<TaxCalculationResultDto>> simulateCalculation(
            @Valid @RequestBody TaxSimulationRequestDto request) {
        TaxCalculationResultDto simulation = taxConfigurationService.simulateCalculation(request);
        return ResponseEntity.ok(ApiResponse.success("Tax calculation simulation completed", simulation));
    }

    @GetMapping("/metrics")
    public ResponseEntity<ApiResponse<TaxOperationalMetricsDto>> getMetrics() {
        TaxOperationalMetricsDto metrics = taxConfigurationService.getOperationalMetrics();
        return ResponseEntity.ok(ApiResponse.success("Tax operational metrics retrieved", metrics));
    }
}
