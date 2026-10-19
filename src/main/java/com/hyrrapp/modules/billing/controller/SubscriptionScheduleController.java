package com.hyrrapp.modules.billing.controller;

import com.hyrrapp.modules.billing.domain.model.BillingIntervalUnit;
import com.hyrrapp.modules.billing.dto.SchedulePreviewDto;
import com.hyrrapp.modules.billing.dto.SubscriptionScheduleDto;
import com.hyrrapp.modules.billing.dto.UpdateScheduleRequest;
import com.hyrrapp.modules.billing.service.SubscriptionScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Customer and tenant self-service controller for subscription billing schedules.
 * All operations enforce server-side tenant isolation through BillingOwnershipGuard.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/billing/subscriptions")
@RequiredArgsConstructor
public class SubscriptionScheduleController {

    private final SubscriptionScheduleService scheduleService;

    @GetMapping("/{id}/schedule")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> getSubscriptionSchedule(@PathVariable("id") Long subscriptionId) {
        SubscriptionScheduleDto schedule = scheduleService.getSubscriptionSchedule(subscriptionId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "schedule", schedule
        ));
    }

    @PostMapping("/{id}/schedule/preview")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> previewScheduleChange(
            @PathVariable("id") Long subscriptionId,
            @RequestParam("unit") BillingIntervalUnit unit,
            @RequestParam(value = "count", defaultValue = "1") int count) {
        SchedulePreviewDto preview = scheduleService.previewScheduleChange(subscriptionId, unit, count);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "preview", preview
        ));
    }

    @PutMapping("/{id}/schedule")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Map<String, Object>> updateSubscriptionSchedule(
            @PathVariable("id") Long subscriptionId,
            @Valid @RequestBody UpdateScheduleRequest request,
            Authentication authentication) {
        String actorEmail = authentication != null ? authentication.getName() : "anonymous";
        SubscriptionScheduleDto updated = scheduleService.updateSubscriptionSchedule(subscriptionId, request, actorEmail);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Subscription schedule configuration updated successfully",
                "schedule", updated
        ));
    }
}
