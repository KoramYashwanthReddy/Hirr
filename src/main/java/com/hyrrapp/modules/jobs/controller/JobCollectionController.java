package com.hyrrapp.modules.jobs.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.dto.CreateJobCollectionRequest;
import com.hyrrapp.modules.jobs.dto.JobCollectionDto;
import com.hyrrapp.modules.jobs.dto.JobStarredItemDto;
import com.hyrrapp.modules.jobs.dto.UpdateJobCollectionRequest;
import com.hyrrapp.modules.jobs.service.JobCollectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/users/me/job-collections")
@RequiredArgsConstructor
public class JobCollectionController {

    private final JobCollectionService jobCollectionService;

    @PostMapping
    public ResponseEntity<ApiResponse<JobCollectionDto>> createCollection(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CreateJobCollectionRequest request) {

        JobCollectionDto response = jobCollectionService.createCollection(userPrincipal.getId(), request);
        return ResponseEntity.ok(ApiResponse.success("Collection created successfully", response));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<JobCollectionDto>>> getUserCollections(
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        List<JobCollectionDto> collections = jobCollectionService.getUserCollections(userPrincipal.getId());
        return ResponseEntity.ok(ApiResponse.success("Collections retrieved successfully", collections));
    }

    @GetMapping("/{collectionId}")
    public ResponseEntity<ApiResponse<JobCollectionDto>> getCollectionDetails(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId) {

        JobCollectionDto collection = jobCollectionService.getCollectionDetails(userPrincipal.getId(), collectionId);
        return ResponseEntity.ok(ApiResponse.success("Collection details retrieved", collection));
    }

    @GetMapping("/{collectionId}/jobs")
    public ResponseEntity<ApiResponse<Page<JobStarredItemDto>>> getCollectionJobs(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        int boundedSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(Math.max(0, page), boundedSize);
        Page<JobStarredItemDto> jobs = jobCollectionService.getCollectionJobs(userPrincipal.getId(), collectionId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Collection jobs retrieved", jobs));
    }

    @PatchMapping("/{collectionId}")
    public ResponseEntity<ApiResponse<JobCollectionDto>> updateCollection(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId,
            @Valid @RequestBody UpdateJobCollectionRequest request) {

        JobCollectionDto updated = jobCollectionService.updateCollection(userPrincipal.getId(), collectionId, request);
        return ResponseEntity.ok(ApiResponse.success("Collection updated successfully", updated));
    }

    @DeleteMapping("/{collectionId}")
    public ResponseEntity<ApiResponse<Void>> deleteCollection(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId) {

        jobCollectionService.deleteCollection(userPrincipal.getId(), collectionId);
        return ResponseEntity.ok(ApiResponse.success("Collection deleted successfully", null));
    }

    @PutMapping("/{collectionId}/jobs/{jobId}")
    public ResponseEntity<ApiResponse<Void>> addJobToCollection(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId,
            @PathVariable Long jobId) {

        jobCollectionService.addJobToCollection(userPrincipal.getId(), collectionId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job added to collection", null));
    }

    @DeleteMapping("/{collectionId}/jobs/{jobId}")
    public ResponseEntity<ApiResponse<Void>> removeJobFromCollection(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long collectionId,
            @PathVariable Long jobId) {

        jobCollectionService.removeJobFromCollection(userPrincipal.getId(), collectionId, jobId);
        return ResponseEntity.ok(ApiResponse.success("Job removed from collection", null));
    }
}
