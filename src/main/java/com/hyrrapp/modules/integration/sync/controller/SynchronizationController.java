package com.hyrrapp.modules.integration.sync.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.sync.dto.*;
import com.hyrrapp.modules.integration.sync.service.SynchronizationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/v1/integrations/instances/{instanceId}/sync-runs")
public class SynchronizationController {
    private final SynchronizationService service;
    @PostMapping public ResponseEntity<ApiResponse<SynchronizationRunDto>> create(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @Valid @RequestBody CreateSynchronizationRunRequest req) { return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Synchronization run queued", service.create(p, instanceId, req))); }
    @GetMapping public ResponseEntity<ApiResponse<Page<SynchronizationRunDto>>> list(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PageableDefault(size = 20) Pageable pageable) { return ResponseEntity.ok(ApiResponse.success("Synchronization runs retrieved", service.list(p, instanceId, pageable))); }
    @GetMapping("/{runId}") public ResponseEntity<ApiResponse<SynchronizationRunDto>> get(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.ok(ApiResponse.success("Synchronization run retrieved", service.get(p, instanceId, runId))); }
    @PostMapping("/{runId}/retry") public ResponseEntity<ApiResponse<SynchronizationRunDto>> retry(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.status(HttpStatus.ACCEPTED).body(ApiResponse.success("Synchronization retry queued", service.retry(p, instanceId, runId))); }
    @PostMapping("/{runId}/cancel") public ResponseEntity<ApiResponse<SynchronizationRunDto>> cancel(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long instanceId, @PathVariable Long runId) { return ResponseEntity.ok(ApiResponse.success("Synchronization run cancelled", service.cancel(p, instanceId, runId))); }
}
