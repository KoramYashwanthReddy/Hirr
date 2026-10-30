package com.hyrrapp.modules.recruitment.compensation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recruitment.compensation.dto.*;
import com.hyrrapp.modules.recruitment.compensation.service.SalaryComparisonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping({"/api/v1/salary-transparency", "/api/candidate/salary-transparency", "/api/v1/candidate/salary-transparency"})
public class SalaryComparisonController {

    private final SalaryComparisonService salaryComparisonService;

    // ─── 1. ADVERTISED JOB SALARY TRANSPARENCY ───

    @GetMapping("/job/{jobId}")
    public ResponseEntity<ApiResponse<AdvertisedSalaryDetailDto>> getAdvertisedSalary(@PathVariable Long jobId) {
        AdvertisedSalaryDetailDto response = salaryComparisonService.getAdvertisedSalary(jobId);
        return ResponseEntity.ok(ApiResponse.success("Advertised salary details retrieved", response));
    }

    // ─── 2. CANDIDATE PERSONAL OFFER COMPENSATION ───

    @GetMapping("/offer/{offerId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<OfferCompensationDetailDto>> getCandidateOfferCompensation(
            @PathVariable Long offerId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        OfferCompensationDetailDto response = salaryComparisonService.getCandidateOfferCompensation(offerId, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Offer compensation details retrieved", response));
    }

    // ─── 3. SIDE-BY-SIDE COMPENSATION COMPARISON MATRIX ───

    @PostMapping("/compare")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<CompensationComparisonMatrixDto>> compareCompensation(
            @Valid @RequestBody List<ComparisonItemReference> items,
            @RequestParam(required = false, defaultValue = "Compensation Comparison") String title,
            @RequestParam(required = false) String notes,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        CompensationComparisonMatrixDto response = salaryComparisonService.compareCompensation(items, title, notes, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Compensation comparison matrix generated", response));
    }

    // ─── 4. SAVED COMPARISONS PERSISTENCE ───

    @GetMapping("/saved-comparisons")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<SavedComparisonResponseDto>>> getSavedComparisons(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<SavedComparisonResponseDto> response = salaryComparisonService.getSavedComparisons(candidateEmail, pageable);
        return ResponseEntity.ok(ApiResponse.success("Saved comparisons retrieved", response));
    }

    @GetMapping("/saved-comparisons/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SavedComparisonResponseDto>> getSavedComparison(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        SavedComparisonResponseDto response = salaryComparisonService.getSavedComparison(id, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Saved comparison workspace retrieved", response));
    }

    @PostMapping("/saved-comparisons")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SavedComparisonResponseDto>> createSavedComparison(
            @Valid @RequestBody SavedComparisonRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        SavedComparisonResponseDto response = salaryComparisonService.saveComparison(request, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Comparison workspace saved successfully", response));
    }

    @PutMapping("/saved-comparisons/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<SavedComparisonResponseDto>> updateSavedComparison(
            @PathVariable Long id,
            @Valid @RequestBody SavedComparisonRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        SavedComparisonResponseDto response = salaryComparisonService.updateSavedComparison(id, request, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Saved comparison workspace updated", response));
    }

    @DeleteMapping("/saved-comparisons/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Void>> deleteSavedComparison(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        String candidateEmail = (userPrincipal != null) ? userPrincipal.getUsername() : null;
        salaryComparisonService.deleteSavedComparison(id, candidateEmail);
        return ResponseEntity.ok(ApiResponse.success("Saved comparison workspace deleted successfully", null));
    }
}

