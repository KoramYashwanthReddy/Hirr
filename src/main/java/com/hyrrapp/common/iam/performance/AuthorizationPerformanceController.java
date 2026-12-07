package com.hyrrapp.common.iam.performance;

import com.hyrrapp.common.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/iam/performance")
@RequiredArgsConstructor
public class AuthorizationPerformanceController {
    private final AuthorizationPerformanceMetrics metrics;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'SYSTEM_ADMIN', 'SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<AuthorizationPerformanceMetrics.Snapshot>> summary() {
        return ResponseEntity.ok(ApiResponse.success("Authorization performance retrieved", metrics.snapshot()));
    }
}
