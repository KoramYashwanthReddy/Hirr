package com.hyrrapp.modules.billing.exception.controller;

import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionCategory;
import com.hyrrapp.modules.billing.exception.domain.SubscriptionExceptionStatus;
import com.hyrrapp.modules.billing.exception.dto.*;
import com.hyrrapp.modules.billing.exception.service.SubscriptionExceptionLifecycleService;
import com.hyrrapp.modules.billing.exception.service.SubscriptionOverrideEvaluationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/subscription-exceptions")
@RequiredArgsConstructor
@Slf4j
public class SubscriptionExceptionCustomerController {

    private final SubscriptionExceptionLifecycleService lifecycleService;
    private final SubscriptionOverrideEvaluationService evaluationService;

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Page<SubscriptionExceptionDto>> listCompanyExceptions(
            @PathVariable Long organizationId,
            @RequestParam(required = false) SubscriptionExceptionStatus status,
            @RequestParam(required = false) SubscriptionExceptionCategory category,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication auth) {
        Pageable pageable = PageRequest.of(page, size);
        Page<SubscriptionExceptionDto> result = lifecycleService.listExceptions(organizationId, status, category, search, pageable, auth);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{exceptionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SubscriptionExceptionDto> getCompanyException(
            @PathVariable Long organizationId,
            @PathVariable Long exceptionId,
            Authentication auth) {
        SubscriptionExceptionDto dto = lifecycleService.getExceptionById(exceptionId, auth);
        if (!organizationId.equals(dto.getCompanyId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(dto);
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SubscriptionExceptionDto> requestException(
            @PathVariable Long organizationId,
            @Valid @RequestBody CreateSubscriptionExceptionRequest request,
            Authentication auth) {
        request.setCompanyId(organizationId);
        SubscriptionExceptionDto created = lifecycleService.createExceptionDraft(request, auth);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/{exceptionId}/cancel")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<SubscriptionExceptionDto> cancelException(
            @PathVariable Long organizationId,
            @PathVariable Long exceptionId,
            Authentication auth) {
        SubscriptionExceptionDto existing = lifecycleService.getExceptionById(exceptionId, auth);
        if (!organizationId.equals(existing.getCompanyId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        SubscriptionExceptionDto cancelled = lifecycleService.cancelException(exceptionId, auth);
        return ResponseEntity.ok(cancelled);
    }

    @GetMapping("/effective-access")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<EffectiveSubscriptionAccessDto> getEffectiveAccess(
            @PathVariable Long organizationId,
            @RequestParam(required = false) Long subscriptionId,
            Authentication auth) {
        EffectiveSubscriptionAccessDto access = evaluationService.getEffectiveAccess(organizationId, subscriptionId, auth);
        return ResponseEntity.ok(access);
    }

    @GetMapping("/{exceptionId}/history")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<SubscriptionExceptionHistoryDto>> getExceptionHistory(
            @PathVariable Long organizationId,
            @PathVariable Long exceptionId,
            Authentication auth) {
        SubscriptionExceptionDto existing = lifecycleService.getExceptionById(exceptionId, auth);
        if (!organizationId.equals(existing.getCompanyId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        List<SubscriptionExceptionHistoryDto> history = lifecycleService.getExceptionHistory(exceptionId, auth);
        return ResponseEntity.ok(history);
    }
}
