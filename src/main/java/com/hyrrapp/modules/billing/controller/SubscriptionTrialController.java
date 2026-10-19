package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.modules.billing.dto.*;
import com.hyrrapp.modules.billing.service.SubscriptionTrialService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Customer and tenant self-service controller for subscription trials, eligibility,
 * and verified trial-to-paid conversions.
 * All operations enforce server-side tenant isolation and billing ownership.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/trials")
@RequiredArgsConstructor
public class SubscriptionTrialController {

    private final SubscriptionTrialService trialService;

    @GetMapping("/eligibility")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> checkEligibility(
            @RequestParam("planId") Long planId,
            Authentication authentication) {
        TrialEligibilityDto eligibility = trialService.evaluateEligibility(planId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "eligibility", eligibility
        ));
    }

    @PostMapping("/start")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> startTrial(
            @Valid @RequestBody StartTrialRequest request,
            Authentication authentication) {
        TrialStatusDto status = trialService.startTrial(request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Trial started successfully",
                "trialStatus", status
        ));
    }

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getCurrentTrialStatus(Authentication authentication) {
        TrialStatusDto status = trialService.getCurrentTrialStatus(authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "trialStatus", status != null ? status : Map.of("active", false)
        ));
    }

    @GetMapping("/status/{subscriptionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getTrialStatus(
            @PathVariable("subscriptionId") Long subscriptionId,
            Authentication authentication) {
        TrialStatusDto status = trialService.getTrialStatus(subscriptionId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "trialStatus", status
        ));
    }

    @PostMapping("/convert")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> convertTrial(
            @Valid @RequestBody ConvertTrialRequest request,
            Authentication authentication) {
        TrialConversionResultDto result = trialService.convertTrialToPaid(request, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Trial converted successfully to active paid subscription",
                "result", result
        ));
    }

    @PostMapping("/cancel/{subscriptionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> cancelTrial(
            @PathVariable("subscriptionId") Long subscriptionId,
            Authentication authentication) {
        TrialStatusDto status = trialService.cancelTrial(subscriptionId, authentication);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Trial canceled successfully",
                "trialStatus", status
        ));
    }
}
