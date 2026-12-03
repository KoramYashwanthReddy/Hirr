package com.hyrrapp.modules.referral.superadmin.killswitch.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.superadmin.killswitch.dto.*;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.EmergencyControlScope;
import com.hyrrapp.modules.referral.superadmin.killswitch.model.ReferralEmergencyControlType;
import com.hyrrapp.modules.referral.superadmin.killswitch.service.ReferralEmergencyControlService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Super Admin REST Controller for Module 85: Emergency Referral Suspension & Credit Issuance Kill-Switch Management.
 */
@Slf4j
@RestController
@RequestMapping({"/api/v1/superadmin/referrals/kill-switch", "/api/superadmin/referrals/kill-switch"})
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('SYSTEM_ADMIN') or hasRole('ADMIN') or hasAuthority('REFERRAL_KILLSWITCH_MANAGE') or hasAuthority('REFERRAL_EMERGENCY_MANAGE')")
public class SuperAdminReferralEmergencyControlController {

    private final ReferralEmergencyControlService emergencyControlService;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<EmergencyControlsSummaryDto>> getControlsSummary() {
        log.debug("SuperAdmin get emergency controls summary requested");
        EmergencyControlsSummaryDto summary = emergencyControlService.getControlsSummary();
        return ResponseEntity.ok(ApiResponse.success("Emergency controls summary retrieved successfully", summary));
    }

    @GetMapping("/controls")
    public ResponseEntity<ApiResponse<List<EmergencyControlStatusDto>>> getAllControls() {
        log.debug("SuperAdmin get all emergency controls requested");
        List<EmergencyControlStatusDto> controls = emergencyControlService.getAllControls();
        return ResponseEntity.ok(ApiResponse.success("Emergency controls catalog retrieved successfully", controls));
    }

    @GetMapping("/controls/{controlId}")
    public ResponseEntity<ApiResponse<EmergencyControlStatusDto>> getControl(
            @PathVariable Long controlId) {
        log.debug("SuperAdmin get control detail: id={}", controlId);
        EmergencyControlStatusDto control = emergencyControlService.getControl(controlId);
        return ResponseEntity.ok(ApiResponse.success("Control detail retrieved successfully", control));
    }

    @GetMapping("/impact")
    public ResponseEntity<ApiResponse<EmergencyControlImpactDto>> previewImpact(
            @RequestParam ReferralEmergencyControlType controlType,
            @RequestParam(defaultValue = "GLOBAL") EmergencyControlScope scope,
            @RequestParam(required = false) Long targetCampaignId) {
        log.debug("SuperAdmin preview impact: type={}, scope={}, campaignId={}", controlType, scope, targetCampaignId);
        EmergencyControlImpactDto impact = emergencyControlService.previewImpact(controlType, scope, targetCampaignId);
        return ResponseEntity.ok(ApiResponse.success("Operational impact analysis computed successfully", impact));
    }

    @PostMapping("/activate")
    public ResponseEntity<ApiResponse<EmergencyControlStatusDto>> activateControl(
            @Valid @RequestBody ActivateEmergencyControlRequest request,
            Authentication authentication) {
        log.warn("SuperAdmin requesting kill-switch activation: type={} scope={} incident={}",
                request.getControlType(), request.getScope(), request.getIncidentReference());
        EmergencyControlStatusDto activated = emergencyControlService.activateControl(request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Emergency control successfully activated", activated));
    }

    @PostMapping("/controls/{controlId}/deactivate")
    public ResponseEntity<ApiResponse<EmergencyControlStatusDto>> deactivateControl(
            @PathVariable Long controlId,
            @Valid @RequestBody DeactivateEmergencyControlRequest request,
            Authentication authentication) {
        log.info("SuperAdmin requesting kill-switch deactivation: controlId={} incident={}",
                controlId, request.getIncidentReference());
        EmergencyControlStatusDto deactivated = emergencyControlService.deactivateControl(controlId, request, authentication);
        return ResponseEntity.ok(ApiResponse.success("Emergency control successfully deactivated", deactivated));
    }

    @GetMapping("/history")
    public ResponseEntity<ApiResponse<Page<EmergencyControlAuditDto>>> getControlHistory(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        log.debug("SuperAdmin get control audit history requested");
        Page<EmergencyControlAuditDto> history = emergencyControlService.getControlAuditHistory(pageable);
        return ResponseEntity.ok(ApiResponse.success("Emergency control audit trail retrieved successfully", history));
    }
}

