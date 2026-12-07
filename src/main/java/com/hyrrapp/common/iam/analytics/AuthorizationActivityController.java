package com.hyrrapp.common.iam.analytics;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.iam.analytics.AuthorizationActivityModels.ActivityResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/iam/analytics")
@RequiredArgsConstructor
public class AuthorizationActivityController {
    private final AuthorizationActivityService service;

    @GetMapping("/authorization-activity")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ActivityResponse>> activity(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Instant fromTime,
            @RequestParam(required = false) Instant toTime,
            @AuthenticationPrincipal UserPrincipal actor) {
        return ResponseEntity.ok(ApiResponse.success("Recorded authorization activity retrieved",
                service.activity(companyId, fromTime, toTime, actor)));
    }
}
