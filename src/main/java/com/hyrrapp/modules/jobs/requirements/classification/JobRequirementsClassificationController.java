package com.hyrrapp.modules.jobs.requirements.classification;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/v1/jobs", "/api/jobs"})
@RequiredArgsConstructor
public class JobRequirementsClassificationController {

    private final JobRequirementsClassificationService classificationService;

    /**
     * Retrieves the structured requirements classification breakdown for a job posting.
     */
    @GetMapping("/{jobId}/requirements/classification")
    public ResponseEntity<ApiResponse<JobRequirementsClassificationDto>> getJobRequirementsClassification(
            @PathVariable Long jobId
    ) {
        JobRequirementsClassificationDto dto = classificationService.getClassificationByJobId(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job requirements classification retrieved successfully", dto));
    }

    /**
     * Updates required and preferred requirement classifications for a job posting.
     * Accessible by authorized recruiters and company admins.
     */
    @PutMapping("/{jobId}/requirements/classification")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobRequirementsClassificationDto>> updateJobRequirementsClassification(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long jobId,
            @RequestBody UpdateRequirementClassificationRequest request
    ) {
        log.info("Updating requirements classification for job {} by user {}", jobId, principal.getId());
        JobRequirementsClassificationDto dto = classificationService.updateClassification(principal, jobId, request);
        return ResponseEntity.ok(ApiResponse.success("Job requirements classification updated successfully", dto));
    }
}

