package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarPrivacyService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/calendar/security")
@RequiredArgsConstructor
public class CalendarSecurityController {

    private final CalendarSecurityService securityService;
    private final CalendarPrivacyService privacyService;

    @GetMapping("/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarSecuritySettingsDto>> getSecuritySettings(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarSecuritySettingsDto dto = securityService.getSecuritySettings(companyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar security settings retrieved successfully", dto));
    }

    @PutMapping("/settings")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarSecuritySettingsDto>> updateSecuritySettings(
            @RequestParam(required = false) Long companyId,
            @RequestBody @Valid CalendarSecuritySettingsDto request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarSecuritySettingsDto updated = securityService.updateSecuritySettings(companyId, request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar security settings updated successfully", updated));
    }

    @PostMapping("/retention/cleanup")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarRetentionCleanupResultDto>> runDataRetentionCleanup(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarRetentionCleanupResultDto result = securityService.runDataRetentionCleanup(companyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar data retention cleanup executed successfully", result));
    }

    @PostMapping("/privacy/sar-export")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'USER')")
    public ResponseEntity<ApiResponse<CalendarPrivacySarExportDto>> exportPersonalCalendarDossier(
            @RequestParam String subjectEmail,
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarPrivacySarExportDto dossier = privacyService.exportSubjectDossier(subjectEmail, companyId, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar personal data dossier exported successfully", dossier));
    }

    @PostMapping("/privacy/anonymize")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<CalendarAnonymizeResultDto>> anonymizeCandidateData(
            @RequestBody @Valid CalendarAnonymizeCandidateRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        CalendarAnonymizeResultDto result = privacyService.anonymizeCandidateData(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Candidate calendar data anonymized successfully", result));
    }

    @PostMapping("/validate-url")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ValidateUrlResponse>> validateOutboundUrl(
            @RequestBody @Valid ValidateUrlRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        ValidateUrlResponse resp = securityService.validateUrl(request, userPrincipal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("URL validation evaluated", resp));
    }
}
