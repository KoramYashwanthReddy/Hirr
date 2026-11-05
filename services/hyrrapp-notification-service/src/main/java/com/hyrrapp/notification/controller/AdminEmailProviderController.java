package com.hyrrapp.notification.controller;

import com.hyrrapp.notification.delivery.EmailDeliveryProviderAdapter;
import com.hyrrapp.notification.delivery.capabilities.EmailProviderCapabilities;
import com.hyrrapp.notification.delivery.capabilities.ProviderDiagnosticsResult;
import com.hyrrapp.notification.delivery.capabilities.ProviderLifecycleState;
import com.hyrrapp.notification.delivery.registry.EmailProviderRegistry;
import com.hyrrapp.notification.delivery.registry.EmailProviderRegistry.ProviderLifecycleAuditEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.*;

/**
 * Module 44: Super Admin / SRE Email Provider Lifecycle Management API.
 */
@Slf4j
@RestController
@RequestMapping("/api/admin/email-providers")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPERADMIN', 'SUPER_ADMIN')")
@RequiredArgsConstructor
public class AdminEmailProviderController {

    private final EmailProviderRegistry providerRegistry;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderDetailDto {
        private String providerId;
        private ProviderLifecycleState state;
        private boolean enabled;
        private EmailProviderCapabilities capabilities;
        private ProviderDiagnosticsResult diagnostics;
        private List<ProviderLifecycleAuditEvent> recentAudits;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProviderLifecycleActionRequest {
        private String reason;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listProviders() {
        List<EmailDeliveryProviderAdapter> adapters = providerRegistry.getAllAdapters();
        List<Map<String, Object>> summaries = new ArrayList<>();

        for (EmailDeliveryProviderAdapter adapter : adapters) {
            String pid = adapter.getProviderId();
            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("providerId", pid);
            summary.put("state", providerRegistry.getLifecycleState(pid));
            summary.put("enabled", providerRegistry.isProviderEnabled(pid));
            summary.put("capabilities", adapter.getCapabilities());
            summaries.add(summary);
        }

        return ResponseEntity.ok(Map.of(
                "success", true,
                "count", summaries.size(),
                "providers", summaries
        ));
    }

    @GetMapping("/{providerId}")
    public ResponseEntity<?> getProvider(@PathVariable String providerId) {
        Optional<EmailDeliveryProviderAdapter> opt = providerRegistry.getAdapter(providerId);
        if (opt.isEmpty()) {
            return ResponseEntity.status(404).body(Map.of(
                    "success", false,
                    "message", "Provider not found: " + providerId
            ));
        }

        EmailDeliveryProviderAdapter adapter = opt.get();
        String pid = adapter.getProviderId();

        ProviderDetailDto detail = ProviderDetailDto.builder()
                .providerId(pid)
                .state(providerRegistry.getLifecycleState(pid))
                .enabled(providerRegistry.isProviderEnabled(pid))
                .capabilities(adapter.getCapabilities())
                .diagnostics(adapter.checkHealthAndDiagnostics())
                .recentAudits(providerRegistry.getAuditHistory(pid))
                .build();

        return ResponseEntity.ok(Map.of(
                "success", true,
                "provider", detail
        ));
    }

    @PostMapping("/{providerId}/enable")
    public ResponseEntity<?> enableProvider(
            @PathVariable String providerId,
            @RequestBody(required = false) ProviderLifecycleActionRequest request,
            Authentication authentication) {

        String actor = resolveActor(authentication);
        String reason = request != null && request.getReason() != null ? request.getReason() : "Administrative enable";

        try {
            providerRegistry.setProviderEnabled(providerId, true, actor, reason);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Email provider '" + providerId + "' successfully enabled",
                    "providerId", providerId,
                    "enabled", true
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @PostMapping("/{providerId}/disable")
    public ResponseEntity<?> disableProvider(
            @PathVariable String providerId,
            @RequestBody(required = false) ProviderLifecycleActionRequest request,
            Authentication authentication) {

        String actor = resolveActor(authentication);
        String reason = request != null && request.getReason() != null ? request.getReason() : "Administrative disable";

        try {
            providerRegistry.setProviderEnabled(providerId, false, actor, reason);
            return ResponseEntity.ok(Map.of(
                    "success", true,
                    "message", "Email provider '" + providerId + "' successfully disabled",
                    "providerId", providerId,
                    "enabled", false
            ));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(404).body(Map.of("success", false, "message", ex.getMessage()));
        }
    }

    @PostMapping("/{providerId}/diagnostics")
    public ResponseEntity<?> runDiagnostics(@PathVariable String providerId) {
        ProviderDiagnosticsResult diagnostics = providerRegistry.runDiagnostics(providerId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "diagnostics", diagnostics
        ));
    }

    @GetMapping("/{providerId}/audits")
    public ResponseEntity<?> getAudits(@PathVariable String providerId) {
        List<ProviderLifecycleAuditEvent> audits = providerRegistry.getAuditHistory(providerId);
        return ResponseEntity.ok(Map.of(
                "success", true,
                "providerId", providerId,
                "audits", audits
        ));
    }

    private String resolveActor(Authentication auth) {
        if (auth == null || auth.getName() == null) {
            return "ADMIN";
        }
        return auth.getName();
    }
}

