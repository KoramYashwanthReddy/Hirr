package com.hyrrapp.modules.support.trustsafety.recruitment.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.*;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RecruitmentAllegationService;
import com.hyrrapp.modules.support.trustsafety.recruitment.service.RecruitmentIntegrityInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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

@RestController
@RequestMapping("/api/v1/support/trust-safety/recruitment/investigations")
@RequiredArgsConstructor
public class RecruitmentIntegrityInvestigationController {

    private final RecruitmentIntegrityInvestigationService investigationService;
    private final RecruitmentAllegationService allegationService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canCreateRecruitmentInvestigation()")
    public ResponseEntity<RecruitmentInvestigationResponse> createRecruitmentInvestigation(
            @Valid @RequestBody CreateRecruitmentInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.createRecruitmentInvestigation(request, principal));
    }

    @GetMapping
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<Page<RecruitmentInvestigationResponse>> searchRecruitmentInvestigations(
            @RequestParam(required = false) String subType,
            @RequestParam(required = false) String finalFinding,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @AuthenticationPrincipal UserPrincipal principal) {
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(investigationService.searchRecruitmentInvestigations(
                subType, finalFinding, companyId, jobId, pageable, principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<RecruitmentInvestigationResponse> getRecruitmentInvestigationById(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getRecruitmentInvestigationById(id, principal));
    }

    @GetMapping("/ref/{reference}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<RecruitmentInvestigationResponse> getRecruitmentInvestigationByReference(
            @PathVariable String reference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getRecruitmentInvestigationByReference(reference, principal));
    }

    @GetMapping("/queues/{queue}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<Page<RecruitmentInvestigationResponse>> getQueueInvestigations(
            @PathVariable String queue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal UserPrincipal principal) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(investigationService.getQueueInvestigations(queue, pageable, principal));
    }

    @GetMapping("/dashboard")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<RecruitmentDashboardStatsDto> getRecruitmentDashboardStats(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getRecruitmentDashboardStats(principal));
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<JobInvestigationContextDto> getJobInvestigationContext(
            @PathVariable Long jobId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getJobInvestigationContext(jobId, principal));
    }

    @GetMapping("/companies/{companyId}")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<CompanyInvestigationContextDto> getCompanyInvestigationContext(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getCompanyInvestigationContext(companyId, principal));
    }

    @PostMapping("/{id}/findings")
    @PreAuthorize("@supportSecurityEvaluator.canRecordRecruitmentFinding()")
    public ResponseEntity<RecruitmentInvestigationResponse> recordInvestigationFinding(
            @PathVariable Long id,
            @Valid @RequestBody RecordInvestigationFindingRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.recordInvestigationFinding(id, request, principal));
    }

    @PostMapping("/{id}/related")
    @PreAuthorize("@supportSecurityEvaluator.canCreateRecruitmentInvestigation()")
    public ResponseEntity<RelatedInvestigationLinkResponse> linkRelatedInvestigation(
            @PathVariable Long id,
            @Valid @RequestBody LinkRelatedInvestigationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investigationService.linkRelatedInvestigation(id, request, principal));
    }

    @GetMapping("/{id}/related")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<List<RelatedInvestigationLinkResponse>> getRelatedInvestigationLinks(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(investigationService.getRelatedInvestigationLinks(id, principal));
    }

    @DeleteMapping("/{id}/related/{linkId}")
    @PreAuthorize("@supportSecurityEvaluator.canCreateRecruitmentInvestigation()")
    public ResponseEntity<Void> removeRelatedInvestigationLink(
            @PathVariable Long id,
            @PathVariable Long linkId,
            @AuthenticationPrincipal UserPrincipal principal) {
        investigationService.removeRelatedInvestigationLink(id, linkId, principal);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/allegations")
    @PreAuthorize("@supportSecurityEvaluator.canManageAllegations()")
    public ResponseEntity<RecruitmentAllegationResponse> recordAllegation(
            @PathVariable Long id,
            @Valid @RequestBody RecordAllegationRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(allegationService.recordAllegation(id, request, principal));
    }

    @GetMapping("/{id}/allegations")
    @PreAuthorize("@supportSecurityEvaluator.canViewRecruitmentDashboard()")
    public ResponseEntity<List<RecruitmentAllegationResponse>> getAllegationsByInvestigationId(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(allegationService.getAllegationsByInvestigationId(id, principal));
    }

    @PatchMapping("/{id}/allegations/{allegationId}")
    @PreAuthorize("@supportSecurityEvaluator.canManageAllegations()")
    public ResponseEntity<RecruitmentAllegationResponse> updateAllegationStatus(
            @PathVariable Long id,
            @PathVariable Long allegationId,
            @Valid @RequestBody UpdateAllegationStatusRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(allegationService.updateAllegationStatus(id, allegationId, request, principal));
    }
}

