package com.hyrrapp.notification.portability.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.notification.portability.dto.UserPortabilityPackageDto;
import com.hyrrapp.notification.portability.service.NotificationDataPortabilityService;
import com.hyrrapp.notification.security.NotificationPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping({"/api/notifications/portability", "/api/v1/notifications/portability"})
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class UserDataPortabilityController {

    private final NotificationDataPortabilityService portabilityService;

    @GetMapping("/export")
    public ResponseEntity<ApiResponse<UserPortabilityPackageDto>> exportUserData(
            @AuthenticationPrincipal NotificationPrincipal principal
    ) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authenticated user context required for data portability export");
        }

        Long userId = principal.getId();
        String actor = principal.getUsername();
        UserPortabilityPackageDto packageDto = portabilityService.exportUserData(userId, actor);
        return ResponseEntity.ok(ApiResponse.success("User notification data exported successfully", packageDto));
    }
}

