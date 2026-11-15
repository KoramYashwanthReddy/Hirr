package com.hyrrapp.modules.jobs.postlaunch.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.postlaunch.dto.CreateProposalRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.ProposalDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.ReviewProposalRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.UpdateProposalProgressRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.ProposalStatus;
import com.hyrrapp.modules.jobs.postlaunch.service.ContinuousImprovementGovernanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/api/v1/admin/jobs/proposals")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class ContinuousImprovementProposalController {

    private final ContinuousImprovementGovernanceService proposalService;

    @PostMapping
    public ResponseEntity<ApiResponse<ProposalDto>> submitProposal(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CreateProposalRequest request) {

        String author = userPrincipal != null ? userPrincipal.getEmail() : "admin@hyrrapp.com";
        ProposalDto created = proposalService.submitProposal(request, author);
        return ResponseEntity.ok(ApiResponse.success("Continuous improvement proposal submitted successfully", created));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page<ProposalDto>>> getProposals(
            @RequestParam(required = false) ProposalStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        Page<ProposalDto> page = proposalService.getProposals(status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Proposals retrieved successfully", page));
    }

    @GetMapping("/{proposalRef}")
    public ResponseEntity<ApiResponse<ProposalDto>> getProposalByRef(@PathVariable String proposalRef) {
        ProposalDto proposal = proposalService.getProposalByRef(proposalRef);
        return ResponseEntity.ok(ApiResponse.success("Proposal details retrieved successfully", proposal));
    }

    @PatchMapping("/{proposalRef}/review")
    public ResponseEntity<ApiResponse<ProposalDto>> reviewProposal(
            @PathVariable String proposalRef,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody ReviewProposalRequest request) {

        String reviewer = userPrincipal != null ? userPrincipal.getEmail() : "reviewer@hyrrapp.com";
        ProposalDto reviewed = proposalService.reviewProposal(proposalRef, request, reviewer);
        return ResponseEntity.ok(ApiResponse.success("Proposal review completed successfully", reviewed));
    }

    @PatchMapping("/{proposalRef}/progress")
    public ResponseEntity<ApiResponse<ProposalDto>> updateProposalProgress(
            @PathVariable String proposalRef,
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody UpdateProposalProgressRequest request) {

        String actor = userPrincipal != null ? userPrincipal.getEmail() : "admin@hyrrapp.com";
        ProposalDto updated = proposalService.updateProposalProgress(proposalRef, request, actor);
        return ResponseEntity.ok(ApiResponse.success("Proposal progress updated successfully", updated));
    }
}

