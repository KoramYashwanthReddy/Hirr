package com.hyrrapp.modules.support.technical.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.dto.DiagnosticCaseDto;
import com.hyrrapp.modules.support.technical.dto.TechnicalWorkspaceMetricsDto;
import com.hyrrapp.modules.support.technical.service.DiagnosticCaseService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/technical/workspace")
@RequiredArgsConstructor
public class TechnicalWorkspaceController {

    private final DiagnosticCaseService diagnosticCaseService;

    @GetMapping("/metrics")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<TechnicalWorkspaceMetricsDto> getMetrics(
            @RequestParam(required = false) String engineerId,
            Authentication authentication
    ) {
        String effectiveEngineerId = engineerId;
        if (effectiveEngineerId == null && authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            effectiveEngineerId = principal.getEmail();
        }
        return ResponseEntity.ok(diagnosticCaseService.getWorkspaceMetrics(effectiveEngineerId));
    }

    @GetMapping("/my-cases")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<Page<DiagnosticCaseDto>> getMyCases(
            @RequestParam(required = false) String engineerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication
    ) {
        String effectiveEngineerId = engineerId;
        if (effectiveEngineerId == null && authentication != null && authentication.getPrincipal() instanceof UserPrincipal principal) {
            effectiveEngineerId = principal.getEmail();
        }
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("updatedAt").descending());
        return ResponseEntity.ok(diagnosticCaseService.getMyCases(effectiveEngineerId, pageable));
    }

    @GetMapping("/unassigned")
    @PreAuthorize("@supportSecurity.canViewTechnicalSupportWorkspace()")
    public ResponseEntity<Page<DiagnosticCaseDto>> getUnassignedCases(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {
        Pageable pageable = PageRequest.of(page, Math.min(size, 100), Sort.by("priority").ascending().and(Sort.by("createdAt").descending()));
        return ResponseEntity.ok(diagnosticCaseService.getUnassignedCases(pageable));
    }
}

