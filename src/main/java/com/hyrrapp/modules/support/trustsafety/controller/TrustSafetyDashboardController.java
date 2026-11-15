package com.hyrrapp.modules.support.trustsafety.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.dto.TrustSafetyDashboardStatsDto;
import com.hyrrapp.modules.support.trustsafety.dto.TrustSafetyInvestigationResponse;
import com.hyrrapp.modules.support.trustsafety.service.TrustSafetyInvestigationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/support/trust-safety")
@RequiredArgsConstructor
public class TrustSafetyDashboardController {

    private final TrustSafetyInvestigationService investigationService;

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<TrustSafetyDashboardStatsDto> getDashboardStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getDashboardStats(principal));
    }

    @GetMapping("/queues/{queueName}")
    @PreAuthorize("@supportSecurityEvaluator.canViewTrustSafetyDashboard()")
    public ResponseEntity<Page<TrustSafetyInvestigationResponse>> getQueueInvestigations(
            @PathVariable String queueName,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @AuthenticationPrincipal UserPrincipal principal) {
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(investigationService.getQueueInvestigations(queueName, pageable, principal));
    }
}

