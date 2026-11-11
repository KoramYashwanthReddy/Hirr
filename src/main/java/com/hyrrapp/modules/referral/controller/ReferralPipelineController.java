package com.hyrrapp.modules.referral.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineDetailDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineItemDto;
import com.hyrrapp.modules.referral.dto.RecruiterReferralPipelineSummaryDto;
import com.hyrrapp.modules.referral.dto.ReferralPipelineTimelineEventDto;
import com.hyrrapp.modules.referral.service.ReferralPipelineService;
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

import java.util.List;

/**
 * REST API Controller for Module 79:
 * Referral Pipeline Monitoring & Candidate Progress Management UI.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/referrals/pipeline")
@RequiredArgsConstructor
public class ReferralPipelineController {

    private final ReferralPipelineService pipelineService;

    @GetMapping("/summary")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruiterReferralPipelineSummaryDto>> getPipelineSummary(
            Authentication authentication,
            @RequestParam(required = false) Long companyId) {

        log.info("REST request for referral pipeline summary, companyId={}", companyId);
        RecruiterReferralPipelineSummaryDto summary = pipelineService.getPipelineSummary(authentication, companyId);
        return ResponseEntity.ok(ApiResponse.success(summary));
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<RecruiterReferralPipelineItemDto>>> listPipeline(
            Authentication authentication,
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) Long jobId,
            @RequestParam(required = false) Long campaignId,
            @RequestParam(required = false) String stage,
            @RequestParam(required = false) Boolean attentionOnly,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "submittedAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction) {

        int clampedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(page, clampedSize, Sort.by(direction, sortBy));

        log.info("REST request to list referral pipeline: companyId={}, stage={}, attentionOnly={}, search='{}', page={}, size={}",
                companyId, stage, attentionOnly, search, page, clampedSize);

        Page<RecruiterReferralPipelineItemDto> result = pipelineService.listPipeline(
                authentication, companyId, search, jobId, campaignId, stage, attentionOnly, pageable);

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/{submissionId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<RecruiterReferralPipelineDetailDto>> getPipelineDetail(
            Authentication authentication,
            @PathVariable Long submissionId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST request for referral pipeline detail: submissionId={}, companyId={}", submissionId, companyId);
        RecruiterReferralPipelineDetailDto detail = pipelineService.getPipelineDetail(authentication, companyId, submissionId);
        return ResponseEntity.ok(ApiResponse.success(detail));
    }

    @GetMapping("/{submissionId}/timeline")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<ReferralPipelineTimelineEventDto>>> getPipelineTimeline(
            Authentication authentication,
            @PathVariable Long submissionId,
            @RequestParam(required = false) Long companyId) {

        log.info("REST request for referral pipeline timeline: submissionId={}, companyId={}", submissionId, companyId);
        List<ReferralPipelineTimelineEventDto> timeline = pipelineService.getPipelineTimeline(authentication, companyId, submissionId);
        return ResponseEntity.ok(ApiResponse.success(timeline));
    }
}

