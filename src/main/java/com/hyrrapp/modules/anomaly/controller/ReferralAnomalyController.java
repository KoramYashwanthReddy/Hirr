package com.hyrrapp.modules.anomaly.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.anomaly.dto.*;
import com.hyrrapp.modules.anomaly.model.AnomalyCategory;
import com.hyrrapp.modules.anomaly.model.AnomalySeverity;
import com.hyrrapp.modules.anomaly.service.ReferralAnomalyDetectionService;
import com.hyrrapp.modules.anomaly.util.TrustedNetworkResolver;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.referral.security.ReferralEvaluationAccessPolicy;
import com.hyrrapp.config.CorrelationContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequiredArgsConstructor
public class ReferralAnomalyController {

    private final ReferralAnomalyDetectionService anomalyService;
    private final TrustedNetworkResolver networkResolver;

    // =========================================================================
    // 1. ANOMALY EVALUATION ENDPOINT (WORKFLOW / INTERNAL / APPLICATION)
    // =========================================================================

    @PostMapping({"/api/v1/referrals/anomalies/evaluate", "/api/referrals/anomalies/evaluate"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<AnomalyEvaluationResponse>> evaluateAnomaly(
            @Valid @RequestBody AnomalyEvaluationRequest request,
            Authentication authentication,
            HttpServletRequest httpRequest
    ) {
        UserPrincipal principal = ReferralEvaluationAccessPolicy.requirePrincipal(authentication);
        if (request.getSubjectType() != null && !"ACCOUNT".equalsIgnoreCase(request.getSubjectType().trim())) {
            throw new AccessDeniedException("Only account self-evaluation is available to clients");
        }
        request.setSubjectType("ACCOUNT");
        request.setSubjectId(ReferralEvaluationAccessPolicy.requireOwnSubject(request.getSubjectId(), principal));
        request.setCompanyId(ReferralEvaluationAccessPolicy.verifiedCompany(request.getCompanyId(), principal));
        request.setRawIp(networkResolver.resolveClientIp(httpRequest));
        String userAgent = httpRequest.getHeader("User-Agent");
        request.setUserAgent(userAgent == null ? null : userAgent.substring(0, Math.min(userAgent.length(), 512)));
        request.setRawClientId(null);
        request.setSessionId(null);
        request.setCorrelationId(CorrelationContext.sanitizeOrGenerate(CorrelationContext.getCorrelationId()));

        log.info("Evaluating referral anomaly detection for activity={}", request.getActivityType());
        AnomalyEvaluationResponse response = anomalyService.evaluateAnomaly(request);
        return ResponseEntity.ok(ApiResponse.success("Anomaly evaluation completed successfully", response));
    }

    // =========================================================================
    // 2. ADMIN ANOMALY RULE MANAGEMENT ENDPOINTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-anomalies/rules", "/api/admin/referral-anomalies/rules"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralAnomalyRuleDto>>> getRules(
            @RequestParam(required = false) AnomalyCategory category,
            @RequestParam(required = false) Boolean enabled,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralAnomalyRuleDto> rules = anomalyService.getRules(category, enabled, pageable);
        return ResponseEntity.ok(ApiResponse.success("Anomaly rules retrieved successfully", PageResponse.of(rules)));
    }

    @GetMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}", "/api/admin/referral-anomalies/rules/{ruleId}"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyRuleDto>> getRuleById(
            @PathVariable Long ruleId
    ) {
        ReferralAnomalyRuleDto dto = anomalyService.getRuleById(ruleId);
        return ResponseEntity.ok(ApiResponse.success("Anomaly rule retrieved successfully", dto));
    }

    @PostMapping({"/api/v1/admin/referral-anomalies/rules", "/api/admin/referral-anomalies/rules"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyRuleDto>> createRule(
            @Valid @RequestBody CreateAnomalyRuleRequest request
    ) {
        log.info("Creating referral anomaly rule code={}", request.getRuleCode());
        ReferralAnomalyRuleDto created = anomalyService.createRule(request);
        return ResponseEntity.ok(ApiResponse.success("Anomaly rule created successfully", created));
    }

    @PutMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}", "/api/admin/referral-anomalies/rules/{ruleId}"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyRuleDto>> updateRule(
            @PathVariable Long ruleId,
            @Valid @RequestBody UpdateAnomalyRuleRequest request
    ) {
        log.info("Updating referral anomaly rule id={}", ruleId);
        ReferralAnomalyRuleDto updated = anomalyService.updateRule(ruleId, request);
        return ResponseEntity.ok(ApiResponse.success("Anomaly rule updated successfully", updated));
    }

    @PatchMapping({"/api/v1/admin/referral-anomalies/rules/{ruleId}/status", "/api/admin/referral-anomalies/rules/{ruleId}/status"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyRuleDto>> toggleRuleStatus(
            @PathVariable Long ruleId,
            @RequestParam boolean enabled
    ) {
        log.info("Toggling anomaly rule id={} status to enabled={}", ruleId, enabled);
        ReferralAnomalyRuleDto updated = anomalyService.toggleRuleStatus(ruleId, enabled);
        return ResponseEntity.ok(ApiResponse.success("Anomaly rule status updated successfully", updated));
    }

    // =========================================================================
    // 3. ADMIN FINDINGS & REVIEW ENDPOINTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-anomalies/findings", "/api/admin/referral-anomalies/findings"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralAnomalyFindingDto>>> getFindings(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) AnomalyCategory category,
            @RequestParam(required = false) AnomalySeverity severity,
            @RequestParam(required = false) String subjectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralAnomalyFindingDto> findings = anomalyService.getFindings(companyId, category, severity, subjectId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Anomaly findings retrieved successfully", PageResponse.of(findings)));
    }

    @GetMapping({"/api/v1/admin/referral-anomalies/findings/{findingId}", "/api/admin/referral-anomalies/findings/{findingId}"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyFindingDto>> getFindingById(
            @PathVariable Long findingId
    ) {
        ReferralAnomalyFindingDto finding = anomalyService.getFindingById(findingId);
        return ResponseEntity.ok(ApiResponse.success("Finding details retrieved successfully", finding));
    }

    @PostMapping({"/api/v1/admin/referral-anomalies/findings/{findingId}/review", "/api/admin/referral-anomalies/findings/{findingId}/review"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<Void>> markFindingReviewed(
            @PathVariable Long findingId
    ) {
        anomalyService.markFindingReviewed(findingId);
        return ResponseEntity.ok(ApiResponse.success("Finding marked as reviewed successfully", null));
    }

    // =========================================================================
    // 4. ADMIN OBSERVATIONS & METRICS ENDPOINTS
    // =========================================================================

    @GetMapping({"/api/v1/admin/referral-anomalies/observations", "/api/admin/referral-anomalies/observations"})
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PageResponse<ReferralContextObservationDto>>> getObservations(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String subjectId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,desc") String sort
    ) {
        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(
                sortParts.length > 1 && "asc".equalsIgnoreCase(sortParts[1]) ? Sort.Direction.ASC : Sort.Direction.DESC,
                sortParts[0]
        );
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.max(1, size), sortObj);

        Page<ReferralContextObservationDto> observations = anomalyService.getObservations(companyId, subjectId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Context observations retrieved successfully", PageResponse.of(observations)));
    }

    @GetMapping({"/api/v1/admin/referral-anomalies/metrics", "/api/admin/referral-anomalies/metrics"})
    @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<ReferralAnomalyMetricsDto>> getMetrics(
            @RequestParam(required = false) Long companyId
    ) {
        ReferralAnomalyMetricsDto metrics = anomalyService.getMetrics(companyId);
        return ResponseEntity.ok(ApiResponse.success("Anomaly metrics retrieved successfully", metrics));
    }
}

