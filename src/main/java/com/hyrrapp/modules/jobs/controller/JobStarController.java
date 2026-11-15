package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.JobStarStatusResponse;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import com.hyrrapp.modules.jobs.service.JobStarService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Slf4j
@RestController
@RequiredArgsConstructor
public class JobStarController {

    private final JobStarService jobStarService;

    @PutMapping("/api/jobs/{jobId}/star")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<JobStarStatusResponse>> starJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {

        JobStarStatusResponse response = jobStarService.starJob(userPrincipal.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.success("Job starred successfully", response));
    }

    @DeleteMapping("/api/jobs/{jobId}/star")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<JobStarStatusResponse>> unstarJob(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {

        JobStarStatusResponse response = jobStarService.unstarJob(userPrincipal.getId(), jobId);
        return ResponseEntity.ok(ApiResponse.success("Job unstarred successfully", response));
    }

    @GetMapping("/api/jobs/{jobId}/star-status")
    public ResponseEntity<ApiResponse<JobStarStatusResponse>> getStarStatus(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {

        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        JobStarStatusResponse response = jobStarService.getStarStatus(userId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Star status retrieved", response));
    }

    @PostMapping("/api/jobs/{jobId}/reconcile-stars")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> reconcileStars(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long jobId) {

        long total = jobStarService.reconcileStarCount(jobId);
        return ResponseEntity.ok(ApiResponse.success(
                "Star count reconciled successfully",
                Map.of("jobId", jobId, "totalStars", total)
        ));
    }

    @GetMapping("/api/users/me/starred-jobs")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<ApiResponse<PageResponse<JobStarredItemDto>>> getStarredJobs(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int boundedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(Math.max(0, page), boundedSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobStarredItemDto> result = jobStarService.getStarredJobs(userPrincipal.getId(), pageable);

        return ResponseEntity.ok(ApiResponse.success("Starred jobs retrieved successfully", PageResponse.of(result)));
    }
}
