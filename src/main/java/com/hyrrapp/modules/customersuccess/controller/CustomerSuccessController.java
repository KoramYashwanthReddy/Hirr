package com.hyrrapp.modules.customersuccess.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import com.hyrrapp.modules.customersuccess.service.*;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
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
public class CustomerSuccessController {

    private final CustomerSuccessRelationshipService relationshipService;
    private final CustomerObjectiveService objectiveService;
    private final CustomerInteractionService interactionService;
    private final RelationshipHealthService healthService;
    private final RelationshipRiskService riskService;
    private final CustomerFollowUpService followUpService;
    private final CustomerSuccessDashboardService dashboardService;
    private final SupportSecurityEvaluator securityEvaluator;

    // =========================================================================
    // 1. Dashboard Metrics
    // =========================================================================

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<CustomerSuccessDashboardDto> getDashboardMetrics() {
        return ResponseEntity.ok(dashboardService.getDashboardMetrics());
    }

    // =========================================================================
    // 2. Company Relationships
    // =========================================================================

    @PostMapping("/relationships")
    @PreAuthorize("@supportSecurity.canManageCustomerSuccess()")
    public ResponseEntity<CompanyRelationshipDto> createRelationship(
            @Valid @RequestBody CreateCompanyRelationshipRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyRelationshipDto created = relationshipService.createRelationship(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/relationships")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<Page<CompanyRelationshipDto>> searchRelationships(
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String segment,
            @RequestParam(required = false) String health,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) Long ownerId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sort,
            @RequestParam(defaultValue = "desc") String direction,
            @AuthenticationPrincipal UserPrincipal principal) {
        
        Sort.Direction dir = "asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(dir, sort));
        
        Page<CompanyRelationshipDto> results = relationshipService.searchRelationships(query, status, segment, health, priority, ownerId, pageable);
        
        // Scrub internal notes if user lacks internal notes permission
        if (!securityEvaluator.canViewInternalCustomerNotes(principal)) {
            results.forEach(r -> r.setInternalOperationalNotes(null));
        }
        return ResponseEntity.ok(results);
    }

    @GetMapping("/relationships/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<CompanyRelationshipDto> getRelationship(
            @PathVariable("id") String id,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyRelationshipDto dto;
        // Check if numeric company ID was provided
        if (id.matches("^\\d+$")) {
            dto = relationshipService.getRelationshipByCompanyId(Long.parseLong(id));
        } else {
            dto = relationshipService.getRelationship(id);
        }

        if (!securityEvaluator.canViewInternalCustomerNotes(principal)) {
            dto.setInternalOperationalNotes(null);
        }
        return ResponseEntity.ok(dto);
    }

    @PutMapping("/relationships/{id}")
    @PreAuthorize("@supportSecurity.canManageCustomerSuccess()")
    public ResponseEntity<CompanyRelationshipDto> updateRelationship(
            @PathVariable("id") String id,
            @Valid @RequestBody UpdateCompanyRelationshipRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyRelationshipDto updated = relationshipService.updateRelationship(id, request, principal);
        return ResponseEntity.ok(updated);
    }

    @PostMapping("/relationships/{id}/assign-owner")
    @PreAuthorize("@supportSecurity.canAssignCustomerSuccessOwner()")
    public ResponseEntity<CompanyRelationshipDto> assignOwner(
            @PathVariable("id") String id,
            @Valid @RequestBody AssignRelationshipOwnerRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CompanyRelationshipDto updated = relationshipService.assignOwner(id, request, principal);
        return ResponseEntity.ok(updated);
    }

    @GetMapping("/relationships/{id}/ownership-history")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<RelationshipOwnershipHistoryDto>> getOwnershipHistory(
            @PathVariable("id") String id) {
        return ResponseEntity.ok(relationshipService.getOwnershipHistory(id));
    }

    // =========================================================================
    // 3. Customer Objectives
    // =========================================================================

    @PostMapping("/relationships/{id}/objectives")
    @PreAuthorize("@supportSecurity.canManageCustomerObjectives()")
    public ResponseEntity<CustomerObjectiveDto> createObjective(
            @PathVariable("id") String relationshipId,
            @Valid @RequestBody CreateCustomerObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CustomerObjectiveDto created = objectiveService.createObjective(relationshipId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/relationships/{id}/objectives")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<CustomerObjectiveDto>> getObjectivesForRelationship(
            @PathVariable("id") String relationshipId) {
        return ResponseEntity.ok(objectiveService.getObjectivesForRelationship(relationshipId));
    }

    @GetMapping("/objectives/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<CustomerObjectiveDto> getObjective(@PathVariable("id") String objectiveId) {
        return ResponseEntity.ok(objectiveService.getObjective(objectiveId));
    }

    @PutMapping("/objectives/{id}")
    @PreAuthorize("@supportSecurity.canManageCustomerObjectives()")
    public ResponseEntity<CustomerObjectiveDto> updateObjective(
            @PathVariable("id") String objectiveId,
            @Valid @RequestBody UpdateCustomerObjectiveRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(objectiveService.updateObjective(objectiveId, request, principal));
    }

    // =========================================================================
    // 4. Customer Interactions Timeline
    // =========================================================================

    @PostMapping("/relationships/{id}/interactions")
    @PreAuthorize("@supportSecurity.canRecordCustomerInteractions()")
    public ResponseEntity<CustomerInteractionDto> recordInteraction(
            @PathVariable("id") String relationshipId,
            @Valid @RequestBody CreateCustomerInteractionRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CustomerInteractionDto recorded = interactionService.recordInteraction(relationshipId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(recorded);
    }

    @GetMapping("/relationships/{id}/interactions")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<Page<CustomerInteractionDto>> getInteractions(
            @PathVariable("id") String relationshipId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "interactionDate"));
        Page<CustomerInteractionDto> results = interactionService.getInteractionsForRelationship(relationshipId, pageable);

        if (!securityEvaluator.canViewInternalCustomerNotes(principal)) {
            results.forEach(i -> i.setInternalNotes(null));
        }
        return ResponseEntity.ok(results);
    }

    @GetMapping("/interactions/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<CustomerInteractionDto> getInteraction(
            @PathVariable("id") String interactionId,
            @AuthenticationPrincipal UserPrincipal principal) {
        CustomerInteractionDto dto = interactionService.getInteraction(interactionId);
        if (!securityEvaluator.canViewInternalCustomerNotes(principal)) {
            dto.setInternalNotes(null);
        }
        return ResponseEntity.ok(dto);
    }

    // =========================================================================
    // 5. Relationship Health Assessments
    // =========================================================================

    @PostMapping("/relationships/{id}/health-assessments")
    @PreAuthorize("@supportSecurity.canManageCustomerHealth()")
    public ResponseEntity<RelationshipHealthAssessmentDto> createHealthAssessment(
            @PathVariable("id") String relationshipId,
            @Valid @RequestBody CreateHealthAssessmentRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RelationshipHealthAssessmentDto created = healthService.createAssessment(relationshipId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/relationships/{id}/health-assessments/latest")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<RelationshipHealthAssessmentDto> getLatestHealthAssessment(
            @PathVariable("id") String relationshipId) {
        RelationshipHealthAssessmentDto dto = healthService.getLatestAssessment(relationshipId);
        return dto != null ? ResponseEntity.ok(dto) : ResponseEntity.noContent().build();
    }

    @GetMapping("/relationships/{id}/health-assessments")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<RelationshipHealthAssessmentDto>> getHealthAssessments(
            @PathVariable("id") String relationshipId) {
        return ResponseEntity.ok(healthService.getAssessmentHistory(relationshipId));
    }

    // =========================================================================
    // 6. Relationship Risks
    // =========================================================================

    @PostMapping("/relationships/{id}/risks")
    @PreAuthorize("@supportSecurity.canManageCustomerRisks()")
    public ResponseEntity<RelationshipRiskDto> createRisk(
            @PathVariable("id") String relationshipId,
            @Valid @RequestBody CreateRelationshipRiskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        RelationshipRiskDto created = riskService.createRisk(relationshipId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/relationships/{id}/risks")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<RelationshipRiskDto>> getRisksForRelationship(
            @PathVariable("id") String relationshipId) {
        return ResponseEntity.ok(riskService.getRisksForRelationship(relationshipId));
    }

    @GetMapping("/risks/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<RelationshipRiskDto> getRisk(@PathVariable("id") String riskId) {
        return ResponseEntity.ok(riskService.getRisk(riskId));
    }

    @PutMapping("/risks/{id}")
    @PreAuthorize("@supportSecurity.canManageCustomerRisks()")
    public ResponseEntity<RelationshipRiskDto> updateRisk(
            @PathVariable("id") String riskId,
            @Valid @RequestBody UpdateRelationshipRiskRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(riskService.updateRisk(riskId, request, principal));
    }

    // =========================================================================
    // 7. Follow-Up Activities
    // =========================================================================

    @PostMapping("/relationships/{id}/follow-ups")
    @PreAuthorize("@supportSecurity.canManageCustomerFollowUps()")
    public ResponseEntity<CustomerFollowUpActivityDto> createFollowUp(
            @PathVariable("id") String relationshipId,
            @Valid @RequestBody CreateFollowUpActivityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        CustomerFollowUpActivityDto created = followUpService.createFollowUp(relationshipId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/relationships/{id}/follow-ups")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<CustomerFollowUpActivityDto>> getFollowUpsForRelationship(
            @PathVariable("id") String relationshipId) {
        return ResponseEntity.ok(followUpService.getFollowUpsForRelationship(relationshipId));
    }

    @GetMapping("/follow-ups/overdue")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<List<CustomerFollowUpActivityDto>> getOverdueFollowUps() {
        return ResponseEntity.ok(followUpService.getOverdueFollowUps());
    }

    @GetMapping("/follow-ups/{id}")
    @PreAuthorize("@supportSecurity.canViewCustomerSuccess()")
    public ResponseEntity<CustomerFollowUpActivityDto> getFollowUp(@PathVariable("id") String activityId) {
        return ResponseEntity.ok(followUpService.getFollowUp(activityId));
    }

    @PutMapping("/follow-ups/{id}")
    @PreAuthorize("@supportSecurity.canManageCustomerFollowUps()")
    public ResponseEntity<CustomerFollowUpActivityDto> updateFollowUp(
            @PathVariable("id") String activityId,
            @Valid @RequestBody UpdateFollowUpActivityRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(followUpService.updateFollowUp(activityId, request, principal));
    }
}
