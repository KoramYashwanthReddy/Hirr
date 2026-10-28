package com.hyrrapp.modules.jobs.authenticity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportDto;
import com.hyrrapp.modules.jobs.authenticity.dto.JobFraudReportRequest;
import com.hyrrapp.modules.jobs.authenticity.service.JobFraudReportingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequiredArgsConstructor
public class JobFraudReportController {

    private final JobFraudReportingService fraudReportingService;

    @PostMapping({"/api/v1/jobs/{jobId}/reports", "/api/jobs/{jobId}/reports"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<JobFraudReportDto>> submitReport(
            @PathVariable Long jobId,
            @Valid @RequestBody JobFraudReportRequest request,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = (principal != null) ? principal.getId() : null;
        String email = (principal != null) ? principal.getEmail() : null;

        JobFraudReportDto report = fraudReportingService.submitReport(jobId, userId, email, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job fraud report submitted successfully. Our trust and safety team will review.", report));
    }

    @GetMapping({"/api/v1/my/job-reports", "/api/my/job-reports", "/api/v1/jobs/my/reports", "/api/jobs/my/reports"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<List<JobFraudReportDto>>> getMyReports(
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = (principal != null) ? principal.getId() : null;
        List<JobFraudReportDto> reports = fraudReportingService.getMyReports(userId);
        return ResponseEntity.ok(ApiResponse.success("Your submitted reports retrieved", reports));
    }

    @GetMapping({"/api/v1/my/job-reports/paginated", "/api/my/job-reports/paginated"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<PageResponse<JobFraudReportDto>>> getMyReportsPaginated(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal principal) {

        Long userId = (principal != null) ? principal.getId() : null;
        Pageable pageable = PageRequest.of(page, Math.min(size, 50), Sort.by(Sort.Direction.DESC, "createdAt"));
        PageResponse<JobFraudReportDto> response = fraudReportingService.getMyReports(userId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Your submitted reports retrieved", response));
    }
}
