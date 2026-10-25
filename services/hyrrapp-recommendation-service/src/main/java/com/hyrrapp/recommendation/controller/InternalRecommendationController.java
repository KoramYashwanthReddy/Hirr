package com.hyrrapp.recommendation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.recommendation.dto.CandidateQualificationView;
import com.hyrrapp.recommendation.dto.EvaluateMatchRequest;
import com.hyrrapp.recommendation.dto.JobCompatibilityResponseDto;
import com.hyrrapp.recommendation.dto.JobPostingCandidateView;
import com.hyrrapp.recommendation.entity.CandidateJobMatch;
import com.hyrrapp.recommendation.repository.CandidateJobMatchRepository;
import com.hyrrapp.recommendation.service.CandidateJobMatchingEngine;
import com.hyrrapp.recommendation.service.CandidateJobMatchingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

@RestController
@RequestMapping("/internal/v1/recommendations")
@RequiredArgsConstructor
@Slf4j
public class InternalRecommendationController {

    private final CandidateJobMatchingEngine matchingEngine;
    private final CandidateJobMatchingService matchingService;
    private final CandidateJobMatchRepository matchRepository;

    @PostMapping("/match/evaluate")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<JobCompatibilityResponseDto>> evaluateDirect(
            @Valid @RequestBody EvaluateMatchRequest request
    ) {
        JobCompatibilityResponseDto result = matchingEngine.evaluate(
                request.getJobRequirements(),
                request.getCandidateProfile(),
                false
        );
        return ResponseEntity.ok(ApiResponse.success("Direct match evaluation completed successfully", result));
    }

    @GetMapping("/match/{candidateId}/{jobId}")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<CandidateJobMatch>> getMatchRecord(
            @PathVariable Long candidateId,
            @PathVariable Long jobId
    ) {
        Optional<CandidateJobMatch> match = matchRepository.findByCandidateIdAndJobId(candidateId, jobId);
        return match.map(m -> ResponseEntity.ok(ApiResponse.success(m)))
                .orElseGet(() -> ResponseEntity.ok(ApiResponse.error("Match record not found", "NOT_FOUND")));
    }

    @PostMapping("/jobs/register")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<String>> registerJob(
            @RequestBody JobPostingCandidateView job
    ) {
        matchingService.registerJobPosting(job);
        return ResponseEntity.ok(ApiResponse.success("Job posting registered successfully in recommendation engine", "REGISTERED"));
    }

    @PostMapping("/candidates/register")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<String>> registerCandidate(
            @RequestBody CandidateQualificationView candidate
    ) {
        matchingService.registerCandidateProfile(candidate);
        return ResponseEntity.ok(ApiResponse.success("Candidate profile registered successfully in recommendation engine", "REGISTERED"));
    }

    @DeleteMapping("/jobs/{jobId}")
    @PreAuthorize("hasRole('INTERNAL_SERVICE')")
    public ResponseEntity<ApiResponse<String>> removeJob(
            @PathVariable Long jobId
    ) {
        matchingService.removeJobPosting(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job posting removed from recommendation engine", "REMOVED"));
    }
}
