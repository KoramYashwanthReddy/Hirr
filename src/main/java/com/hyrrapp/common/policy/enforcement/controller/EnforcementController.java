package com.hyrrapp.common.policy.enforcement.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService.DistributionSummary;
import com.hyrrapp.common.policy.enforcement.dto.EnforcementDtos.*;
import com.hyrrapp.common.policy.enforcement.entity.DomainAdapterEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeConfigEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementModeHistoryEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementPointEntity;
import com.hyrrapp.common.policy.enforcement.entity.EnforcementVerificationRunEntity;
import com.hyrrapp.common.policy.enforcement.mode.EnforcementModeGovernanceService;
import com.hyrrapp.common.policy.enforcement.mode.EnforcementModeGovernanceService.TransitionPreview;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.CompatibilityStatus;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.obligation.MandatoryObligationRegistry;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService.ParityCoverageReport;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import com.hyrrapp.common.policy.enforcement.readiness.EnforcementReadinessService;
import com.hyrrapp.common.policy.enforcement.readiness.EnforcementReadinessService.DomainReadinessReport;
import com.hyrrapp.common.policy.enforcement.readiness.EnforcementReadinessService.Phase08ReadinessReport;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Administrative APIs for Distributed Policy Enforcement, Modes, Inventory, Health & Readiness.
 */
@RestController
@RequestMapping("/api/v1/iam/enforcement")
@RequiredArgsConstructor
public class EnforcementController {

    private final DomainAdapterRegistryService adapterRegistry;
    private final PolicyDistributionService distributionService;
    private final EnforcementModeGovernanceService modeGovernance;
    private final DecisionParityService parityService;
    private final MandatoryObligationRegistry obligationRegistry;
    private final EnforcementCacheService cacheService;
    private final EnforcementReadinessService readinessService;
    private final CanonicalPolicyDecisionPoint pdp;
    private final EnforcementDtoMapper mapper;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementOverviewDto>> overview() {
        List<DomainAdapterEntity> adapters = adapterRegistry.listAdapters();
        int compatible = (int) adapters.stream().filter(a -> CompatibilityStatus.COMPATIBLE.name().equals(a.getCompatibilityStatus())).count();
        List<EnforcementPointEntity> points = adapterRegistry.listEnforcementPoints(null);
        int verifiedEps = (int) points.stream().filter(EnforcementPointEntity::isEnforcedVerified).count();
        int missingEps = (int) points.stream().filter(EnforcementPointEntity::isMissingEnforcement).count();
        DistributionSummary dist = distributionService.summary();
        ParityCoverageReport parity = parityService.computeCoverage(null);
        Phase08ReadinessReport phase08 = readinessService.evaluatePhase08Readiness();

        EnforcementOverviewDto dto = new EnforcementOverviewDto(
                adapters.size(), compatible, adapters.size() - compatible,
                points.size(), verifiedEps, missingEps,
                dist.totalConsumers(), dist.acknowledgedConsumers(), dist.staleConsumers(),
                parity.totalShadowEvaluations(), parity.totalComparisons(),
                parity.comparabilityPct(), parity.unresolvedSecurityBlockers(),
                phase08.module40ImplementationReadiness(), phase08.phase08ImplementationReadiness(),
                obligationRegistry.supportedCodes().stream().sorted().toList(),
                Instant.now());
        return ResponseEntity.ok(ApiResponse.success("Enforcement overview retrieved", dto));
    }

    @GetMapping("/modes")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN','COMPANY_OWNER','COMPANY_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> modes(
            @RequestParam(required = false) String domainId,
            @RequestParam(required = false) Long tenantId,
            @AuthenticationPrincipal UserPrincipal principal) {
        mapper.authorizeDiagnosticScope(tenantId, principal);
        List<EnforcementModeConfigDto> configs = modeGovernance.listConfigs(domainId).stream()
                .filter(c -> tenantId == null || tenantId.equals(c.getCompanyId()))
                .map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Enforcement modes retrieved", Map.of(
                "supportedModes", Arrays.stream(EnforcementMode.values()).map(Enum::name).toList(),
                "configurations", configs)));
    }

    @PostMapping("/modes/preview")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<TransitionPreview>> previewTransition(
            @Valid @RequestBody ModeTransitionRequest request) {
        TransitionPreview preview = modeGovernance.previewTransition(
                request.domainId(), request.serviceName(), request.operationName(),
                request.resourceType(), request.companyId(), request.proposedMode(), request.pilotCohort());
        return ResponseEntity.ok(ApiResponse.success("Mode transition preview computed", preview));
    }

    @PostMapping("/modes/transition")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementModeConfigDto>> transitionMode(
            @Valid @RequestBody ModeTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementModeConfigEntity updated = modeGovernance.transitionMode(
                request.domainId(), request.serviceName(), request.operationName(),
                request.resourceType(), request.companyId(), request.proposedMode(),
                request.pilotCohort(), request.reason(), request.expectedVersion(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Enforcement mode transitioned", mapper.toDto(updated)));
    }

    @PostMapping("/modes/emergency-restrict")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementModeConfigDto>> emergencyRestrict(
            @Valid @RequestBody EmergencyRestrictionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementModeConfigEntity restricted = modeGovernance.emergencyRestrict(
                request.domainId(), request.serviceName(), request.operationName(),
                request.resourceType(), request.companyId(), request.reason(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Emergency enforcement restriction activated", mapper.toDto(restricted)));
    }

    @PostMapping("/modes/rollback")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementModeConfigDto>> rollback(
            @Valid @RequestBody ModeTransitionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        EnforcementModeConfigEntity rolledBack = modeGovernance.rollbackMode(
                request.domainId(), request.serviceName(), request.operationName(),
                request.resourceType(), request.companyId(), request.proposedMode(),
                request.reason(), principal.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Enforcement mode rolled back safely", mapper.toDto(rolledBack)));
    }

    @GetMapping("/modes/history")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<EnforcementModeHistoryEntity>>> modeHistory(
            @RequestParam(required = false) String configId) {
        return ResponseEntity.ok(ApiResponse.success("Mode transition history retrieved", modeGovernance.history(configId)));
    }

    @GetMapping("/points")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<EnforcementPointDto>>> enforcementPoints(
            @RequestParam(required = false) String domainId) {
        List<EnforcementPointDto> list = adapterRegistry.listEnforcementPoints(domainId).stream().map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Enforcement point inventory retrieved", list));
    }

    @GetMapping("/points/missing")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<EnforcementPointDto>>> missingEnforcementPoints() {
        List<EnforcementPointDto> list = adapterRegistry.listMissingEnforcementFindings().stream().map(mapper::toDto).toList();
        return ResponseEntity.ok(ApiResponse.success("Missing enforcement findings retrieved", list));
    }

    @PostMapping("/diagnostics/evaluate")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementDecision>> diagnosticEvaluate(
            @Valid @RequestBody EnforcementRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Diagnostic PDP evaluation executed",
                pdp.evaluate(request, EnforcementMode.LEGACY_WITH_SHADOW)));
    }

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> health() {
        Phase08ReadinessReport report = readinessService.evaluatePhase08Readiness();
        return ResponseEntity.ok(ApiResponse.success("Distributed enforcement health retrieved", Map.of(
                "postgresConnected", report.postgresConnected(),
                "redisConnected", cacheService.isRedisHealthy(),
                "distribution", report.distributionSummary(),
                "supportedObligations", obligationRegistry.supportedCodes().stream().sorted().toList(),
                "evaluatedAt", report.evaluatedAt())));
    }

    @GetMapping("/readiness/domains/{domainId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<DomainReadinessReport>> domainReadiness(@PathVariable String domainId) {
        return ResponseEntity.ok(ApiResponse.success("Domain readiness retrieved", readinessService.evaluateDomainReadiness(domainId)));
    }

    @GetMapping("/readiness/phase-08")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<Phase08ReadinessReport>> phase08Readiness() {
        return ResponseEntity.ok(ApiResponse.success("Phase 08 readiness retrieved", readinessService.evaluatePhase08Readiness()));
    }

    @PostMapping("/verification-runs")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN')")
    public ResponseEntity<ApiResponse<EnforcementVerificationRunEntity>> triggerVerificationRun(
            @RequestParam(defaultValue = "PHASE_08") String scope,
            @RequestParam(required = false) String domainId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(ApiResponse.success("Verification run recorded",
                readinessService.recordVerificationRun(scope, domainId, principal.getUsername())));
    }

    @GetMapping("/verification-runs")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN','SYSTEM_ADMIN','SECURITY_ADMIN','AUDIT_ADMIN','COMPLIANCE_ADMIN')")
    public ResponseEntity<ApiResponse<List<EnforcementVerificationRunEntity>>> listVerificationRuns() {
        return ResponseEntity.ok(ApiResponse.success("Verification runs retrieved", readinessService.listVerificationRuns()));
    }
}
