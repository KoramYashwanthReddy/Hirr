package com.hyrrapp.common.iam.migration;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/iam/migration")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN', 'AUDIT_ADMIN')")
public class IamMigrationPreflightController {
    private final IamMigrationPreflightService service;

    @GetMapping("/inventory")
    public ResponseEntity<ApiResponse<IamMigrationPreflightService.Inventory>> inventory() {
        return ResponseEntity.ok(ApiResponse.success("IAM migration preflight inventory retrieved", service.inventory()));
    }
}
