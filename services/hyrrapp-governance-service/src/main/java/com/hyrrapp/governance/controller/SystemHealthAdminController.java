package com.hyrrapp.governance.controller;

import com.hyrrapp.governance.dto.SystemHealthResponse;
import com.hyrrapp.governance.service.PlatformGovernanceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/system-health")
@RequiredArgsConstructor
public class SystemHealthAdminController {

    private final PlatformGovernanceService platformGovernanceService;

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")
    public ResponseEntity<SystemHealthResponse> getSystemHealth() {
        return ResponseEntity.ok(platformGovernanceService.getSystemHealth());
    }
}
