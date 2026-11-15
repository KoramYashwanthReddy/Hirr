package com.hyrrapp.modules.customersuccess.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/customer-success")
@RequiredArgsConstructor
public class CompanyOnboardingController {

    private final CompanyOnboardingService onboardingService;
    private final OnboardingTemplateService templateService;
    private final OnboardingBlockerService blockerService;
    private final CompanyAdoptionService adoptionService;
    private final ProactiveSupportEngineService proactiveService;

    // =========================================================================
    // 1. Dashboard Metrics
    // =========================================================================

    @GetMapping("/onboarding/dashboard")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<OnboardingDashboardMetricsDto> getOnboardingDashboard() {
        return ResponseEntity.ok(proactiveService.getDashboardMetrics());
    }

    // =========================================================================
    // 2. Templates Management
    // =========================================================================

    @GetMapping("/onboarding/templates")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<List<OnboardingTemplateDto>> listTemplates() {
        return ResponseEntity.ok(templateService.listTemplates());
    }

    @GetMapping("/onboarding/templates/{id}")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<OnboardingTemplateDto> getTemplate(@PathVariable("id") String templateId) {
        return ResponseEntity.ok(templateService.getTemplate(templateId));
    }

    @PostMapping("/onboarding/templates")
    @PreAuthorize("@supportSecurity.canManageOnboardingTemplates()")
    public ResponseEntity<OnboardingTemplateDto> createTemplate(
            @Valid @RequestBody CreateOnboardingTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(templateService.createTemplate(request, principal));
    }

    @PutMapping("/onboarding/templates/{id}")
    @PreAuthorize("@supportSecurity.canManageOnboardingTemplates()")
    public ResponseEntity<OnboardingTemplateDto> updateTemplate(
            @PathVariable("id") String templateId,
            @Valid @RequestBody UpdateOnboardingTemplateRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(templateService.updateTemplate(templateId, request, principal));
    }

    @PostMapping("/onboarding/templates/{id}/publish")
    @PreAuthorize("@supportSecurity.canManageOnboardingTemplates()")
    public ResponseEntity<OnboardingTemplateDto> publishTemplate(
            @PathVariable("id") String templateId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(templateService.publishTemplate(templateId, principal));
    }

    @PostMapping("/onboarding/templates/{id}/retire")
    @PreAuthorize("@supportSecurity.canManageOnboardingTemplates()")
    public ResponseEntity<OnboardingTemplateDto> retireTemplate(
            @PathVariable("id") String templateId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(templateService.retireTemplate(templateId, principal));
    }

    // =========================================================================
    // 3. Company Onboarding Workflows
    // =========================================================================

    @PostMapping("/onboarding")
    @PreAuthorize("@supportSecurity.canManageCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingDto> startOnboarding(
            @Valid @RequestBody StartOnboardingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(onboardingService.startOnboarding(request, principal));
    }

    @GetMapping("/onboarding")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<Page<CompanyOnboardingDto>> searchOnboardings(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long ownerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sort));
        return ResponseEntity.ok(onboardingService.searchOnboardings(query, status, companyId, ownerId, pageable));
    }

    @GetMapping("/onboarding/{id}")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingDto> getOnboarding(@PathVariable("id") String onboardingId) {
        return ResponseEntity.ok(onboardingService.getOnboarding(onboardingId));
    }

    @GetMapping("/onboarding/company/{companyId}")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingDto> getOnboardingForCompany(@PathVariable("companyId") Long companyId) {
        CompanyOnboardingDto dto = onboardingService.getOnboardingForCompany(companyId);
        return dto != null ? ResponseEntity.ok(dto) : ResponseEntity.noContent().build();
    }

    @PutMapping("/onboarding/{id}/status")
    @PreAuthorize("@supportSecurity.canManageCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingDto> updateOnboardingStatus(
            @PathVariable("id") String onboardingId,
            @Valid @RequestBody UpdateOnboardingStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(onboardingService.updateOnboardingStatus(onboardingId, request, principal));
    }

    @PostMapping("/onboarding/{id}/assign-owner")
    @PreAuthorize("@supportSecurity.canManageCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingDto> assignOwner(
            @PathVariable("id") String onboardingId,
            @Valid @RequestBody AssignOnboardingOwnerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(onboardingService.assignOnboardingOwner(onboardingId, request, principal));
    }

    @GetMapping("/onboarding/{id}/milestones")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<List<CompanyOnboardingMilestoneDto>> getMilestones(@PathVariable("id") String onboardingId) {
        return ResponseEntity.ok(onboardingService.getMilestones(onboardingId));
    }

    @PutMapping("/onboarding/milestones/{id}/status")
    @PreAuthorize("@supportSecurity.canManageCompanyOnboarding()")
    public ResponseEntity<CompanyOnboardingMilestoneDto> updateMilestoneStatus(
            @PathVariable("id") String milestoneId,
            @Valid @RequestBody UpdateMilestoneStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(onboardingService.updateMilestoneStatus(milestoneId, request, principal));
    }

    // =========================================================================
    // 4. Onboarding Blockers
    // =========================================================================

    @PostMapping("/onboarding/{id}/blockers")
    @PreAuthorize("@supportSecurity.canManageOnboardingBlockers()")
    public ResponseEntity<OnboardingBlockerDto> createBlocker(
            @PathVariable("id") String onboardingId,
            @Valid @RequestBody CreateBlockerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(blockerService.createBlocker(onboardingId, request, principal));
    }

    @GetMapping("/onboarding/{id}/blockers")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<List<OnboardingBlockerDto>> getBlockers(@PathVariable("id") String onboardingId) {
        return ResponseEntity.ok(blockerService.getBlockers(onboardingId));
    }

    @GetMapping("/onboarding/blockers/{id}")
    @PreAuthorize("@supportSecurity.canViewCompanyOnboarding()")
    public ResponseEntity<OnboardingBlockerDto> getBlocker(@PathVariable("id") String blockerId) {
        return ResponseEntity.ok(blockerService.getBlocker(blockerId));
    }

    @PostMapping("/onboarding/blockers/{id}/resolve")
    @PreAuthorize("@supportSecurity.canManageOnboardingBlockers()")
    public ResponseEntity<OnboardingBlockerDto> resolveBlocker(
            @PathVariable("id") String blockerId,
            @Valid @RequestBody ResolveBlockerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(blockerService.resolveBlocker(blockerId, request, principal));
    }

    // =========================================================================
    // 5. Adoption Monitoring
    // =========================================================================

    @PostMapping("/adoption/signals")
    @PreAuthorize("@supportSecurity.canIngestAdoptionSignals()")
    public ResponseEntity<AdoptionSignalDto> ingestSignal(@Valid @RequestBody IngestAdoptionSignalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adoptionService.ingestSignal(request));
    }

    @GetMapping("/adoption/company/{companyId}/summary")
    @PreAuthorize("@supportSecurity.canViewAdoptionMetrics()")
    public ResponseEntity<CompanyAdoptionSummaryDto> getCompanyAdoptionSummary(
            @PathVariable("companyId") Long companyId,
            @RequestParam(defaultValue = "LAST_30_DAYS") String period) {
        return ResponseEntity.ok(adoptionService.getCompanyAdoptionSummary(companyId, period));
    }

    @GetMapping("/adoption/company/{companyId}/trend")
    @PreAuthorize("@supportSecurity.canViewAdoptionMetrics()")
    public ResponseEntity<AdoptionTrendDto> getAdoptionTrend(
            @PathVariable("companyId") Long companyId,
            @RequestParam(defaultValue = "OVERALL_ADOPTION") String metricKey,
            @RequestParam(defaultValue = "LAST_30_DAYS") String period) {
        return ResponseEntity.ok(adoptionService.getAdoptionTrend(companyId, metricKey, period));
    }

    @PostMapping("/adoption/company/{companyId}/collect")
    @PreAuthorize("@supportSecurity.canIngestAdoptionSignals()")
    public ResponseEntity<List<AdoptionSignalDto>> collectAuthoritativeSignals(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(adoptionService.collectAuthoritativeSignalsForCompany(companyId));
    }

    // =========================================================================
    // 6. Proactive Support Rules & Recommendations
    // =========================================================================

    @GetMapping("/proactive/rules")
    @PreAuthorize("@supportSecurity.canViewProactiveRecommendations()")
    public ResponseEntity<List<ProactiveRuleDto>> listRules() {
        return ResponseEntity.ok(proactiveService.listRules());
    }

    @GetMapping("/proactive/rules/{id}")
    @PreAuthorize("@supportSecurity.canViewProactiveRecommendations()")
    public ResponseEntity<ProactiveRuleDto> getRule(@PathVariable("id") String ruleId) {
        return ResponseEntity.ok(proactiveService.getRule(ruleId));
    }

    @PostMapping("/proactive/rules")
    @PreAuthorize("@supportSecurity.canManageProactiveRules()")
    public ResponseEntity<ProactiveRuleDto> createRule(
            @Valid @RequestBody CreateProactiveRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(proactiveService.createRule(request, principal));
    }

    @PutMapping("/proactive/rules/{id}")
    @PreAuthorize("@supportSecurity.canManageProactiveRules()")
    public ResponseEntity<ProactiveRuleDto> updateRule(
            @PathVariable("id") String ruleId,
            @Valid @RequestBody UpdateProactiveRuleRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(proactiveService.updateRule(ruleId, request, principal));
    }

    @PostMapping("/proactive/evaluate/company/{companyId}")
    @PreAuthorize("@supportSecurity.canTriggerAdoptionEvaluation()")
    public ResponseEntity<List<ProactiveRecommendationDto>> evaluateCompany(@PathVariable("companyId") Long companyId) {
        return ResponseEntity.ok(proactiveService.evaluateCompany(companyId));
    }

    @PostMapping("/proactive/evaluate/scheduled")
    @PreAuthorize("@supportSecurity.canTriggerAdoptionEvaluation()")
    public ResponseEntity<AdoptionEvaluationRunDto> triggerScheduledEvaluation() {
        return ResponseEntity.ok(proactiveService.runScheduledEvaluation());
    }

    @GetMapping("/proactive/recommendations")
    @PreAuthorize("@supportSecurity.canViewProactiveRecommendations()")
    public ResponseEntity<Page<ProactiveRecommendationDto>> searchRecommendations(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String severity,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long ownerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "detectionDate") String sort,
            @RequestParam(defaultValue = "desc") String direction) {
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sort));
        return ResponseEntity.ok(proactiveService.searchRecommendations(query, status, severity, companyId, ownerId, pageable));
    }

    @GetMapping("/proactive/recommendations/{id}")
    @PreAuthorize("@supportSecurity.canViewProactiveRecommendations()")
    public ResponseEntity<ProactiveRecommendationDto> getRecommendation(@PathVariable("id") String recommendationId) {
        return ResponseEntity.ok(proactiveService.getRecommendation(recommendationId));
    }

    @PutMapping("/proactive/recommendations/{id}")
    @PreAuthorize("@supportSecurity.canManageProactiveRecommendations()")
    public ResponseEntity<ProactiveRecommendationDto> updateRecommendation(
            @PathVariable("id") String recommendationId,
            @Valid @RequestBody UpdateRecommendationStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(proactiveService.updateRecommendation(recommendationId, request, principal));
    }
}

