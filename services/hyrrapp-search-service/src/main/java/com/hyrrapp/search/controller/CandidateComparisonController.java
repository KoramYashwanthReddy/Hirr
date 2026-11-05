package com.hyrrapp.search.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.comparison.*;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST Controller for Recruitment Search Result Comparison and Evaluation (Module 70).
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/search/comparison")
@RequiredArgsConstructor
public class CandidateComparisonController {

    private final CandidateComparisonService comparisonService;

    /**
     * Evaluates a cohort of candidates against a common job requisition.
     */
    @PostMapping("/evaluate")
    public ResponseEntity<ApiResponse<CandidateComparisonEvaluationResponseDto>> evaluateComparison(
            @RequestBody CandidateComparisonEvaluationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate comparison evaluation requested for jobId={}, candidates={}",
                request.getJobId(), request.getCandidateIds());

        try {
            CandidateComparisonEvaluationResponseDto response = comparisonService.evaluateComparison(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Candidate comparison evaluated successfully", response));
        } catch (IllegalArgumentException e) {
            log.warn("Invalid candidate comparison request: {}", e.getMessage());
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_COMPARISON_REQUEST"));
        } catch (SecurityException e) {
            log.warn("Unauthorized candidate comparison access: {}", e.getMessage());
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "COMPARISON_ACCESS_DENIED"));
        }
    }

    /**
     * Saves a candidate comparison snapshot.
     */
    @PostMapping("/save")
    public ResponseEntity<ApiResponse<SavedCandidateComparisonDto>> saveComparison(
            @RequestBody SaveCandidateComparisonRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Save candidate comparison requested: name='{}', jobId={}", request.getName(), request.getJobId());

        try {
            SavedCandidateComparisonDto saved = comparisonService.saveComparison(request, principal);
            return ResponseEntity.ok(ApiResponse.success("Candidate comparison saved successfully", saved));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "INVALID_SAVE_COMPARISON_REQUEST"));
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "SAVE_COMPARISON_ACCESS_DENIED"));
        }
    }

    /**
     * Retrieves all saved comparisons for the calling tenant.
     */
    @GetMapping("/saved")
    public ResponseEntity<ApiResponse<List<SavedCandidateComparisonDto>>> getSavedComparisons(
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        List<SavedCandidateComparisonDto> list = comparisonService.getSavedComparisons(principal);
        return ResponseEntity.ok(ApiResponse.success("Saved comparisons retrieved successfully", list));
    }

    /**
     * Retrieves a saved comparison by ID.
     */
    @GetMapping("/saved/{id}")
    public ResponseEntity<ApiResponse<SavedCandidateComparisonDto>> getSavedComparisonById(
            @PathVariable Long id,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            SavedCandidateComparisonDto dto = comparisonService.getSavedComparisonById(id, principal);
            return ResponseEntity.ok(ApiResponse.success("Saved comparison retrieved successfully", dto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "COMPARISON_NOT_FOUND"));
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "COMPARISON_ACCESS_DENIED"));
        }
    }

    /**
     * Deletes a saved comparison by ID.
     */
    @DeleteMapping("/saved/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteSavedComparison(
            @PathVariable Long id,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        try {
            comparisonService.deleteSavedComparison(id, principal);
            return ResponseEntity.ok(ApiResponse.success("Saved comparison deleted successfully", null));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage(), "COMPARISON_NOT_FOUND"));
        } catch (SecurityException e) {
            return ResponseEntity.status(403).body(ApiResponse.error(e.getMessage(), "COMPARISON_ACCESS_DENIED"));
        }
    }

    /**
     * Exports a side-by-side comparison matrix as an RFC-4180 CSV file.
     */
    @PostMapping(value = "/export", produces = "text/csv")
    public ResponseEntity<byte[]> exportComparisonCsv(
            @RequestBody CandidateComparisonEvaluationRequest request,
            @AuthenticationPrincipal SearchPrincipal principal
    ) {
        log.info("REST: Candidate comparison CSV export requested for jobId={}", request.getJobId());

        byte[] csvBytes = comparisonService.exportComparisonCsv(request, principal);
        String filename = "candidate_comparison_job_" + request.getJobId() + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csvBytes);
    }
}

