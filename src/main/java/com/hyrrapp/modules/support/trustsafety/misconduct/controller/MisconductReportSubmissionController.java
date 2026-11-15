package com.hyrrapp.modules.support.trustsafety.misconduct.controller;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.ReportInfoRequestResponse;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.RespondToInfoRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.SubmitMisconductReportRequest;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.UserVisibleReportResponse;
import com.hyrrapp.modules.support.trustsafety.misconduct.service.MisconductReportService;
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

@RestController
@RequestMapping("/api/v1/support/trust-safety/reports")
@RequiredArgsConstructor
public class MisconductReportSubmissionController {

    private final MisconductReportService reportService;

    @PostMapping
    @PreAuthorize("@supportSecurityEvaluator.canSubmitMisconductReport()")
    public ResponseEntity<UserVisibleReportResponse> submitReport(
            @Valid @RequestBody SubmitMisconductReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reportService.submitReport(request, principal));
    }

    @GetMapping("/mine")
    @PreAuthorize("@supportSecurityEvaluator.canViewOwnMisconductReports()")
    public ResponseEntity<Page<UserVisibleReportResponse>> getMyReports(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") String direction,
            @AuthenticationPrincipal UserPrincipal principal) {
        Sort sort = Sort.by(Sort.Direction.fromString(direction), sortBy);
        Pageable pageable = PageRequest.of(page, size, sort);
        return ResponseEntity.ok(reportService.getMyReports(principal, pageable));
    }

    @GetMapping("/{reportId}")
    public ResponseEntity<UserVisibleReportResponse> getMyReportById(
            @PathVariable Long reportId,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.getMyReportById(reportId, principal));
    }

    @GetMapping("/reference/{reportReference}")
    public ResponseEntity<UserVisibleReportResponse> getMyReportByReference(
            @PathVariable String reportReference,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.getMyReportByReference(reportReference, principal));
    }

    @PostMapping("/{reportId}/additional-information/{requestId}")
    public ResponseEntity<ReportInfoRequestResponse> respondToInfoRequest(
            @PathVariable Long reportId,
            @PathVariable Long requestId,
            @Valid @RequestBody RespondToInfoRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(reportService.respondToInfoRequest(reportId, requestId, request, principal));
    }
}

