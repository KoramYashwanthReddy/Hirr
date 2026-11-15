package com.hyrrapp.modules.jobs.responsiveness.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.responsiveness.dto.JobResponsivenessSignalDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.ResponsivenessMeasurementDetailDto;
import com.hyrrapp.modules.jobs.responsiveness.service.JobResponsivenessSignalService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping({"/api/jobs", "/api/v1/jobs"})
@RequiredArgsConstructor
public class JobResponsivenessController {

    private final JobResponsivenessSignalService responsivenessSignalService;

    @GetMapping("/{jobId}/responsiveness")
    public ResponseEntity<ApiResponse<JobResponsivenessSignalDto>> getJobResponsiveness(
            @PathVariable Long jobId) {

        JobResponsivenessSignalDto signal = responsivenessSignalService.resolveJobResponsivenessSignal(jobId);
        return ResponseEntity.ok(ApiResponse.success("Job responsiveness signal retrieved successfully", signal));
    }

    @GetMapping("/companies/{companyId}/responsiveness")
    public ResponseEntity<ApiResponse<JobResponsivenessSignalDto>> getCompanyResponsiveness(
            @PathVariable Long companyId) {

        JobResponsivenessSignalDto signal = responsivenessSignalService.resolveCompanyResponsivenessSignal(companyId);
        return ResponseEntity.ok(ApiResponse.success("Company responsiveness signal retrieved successfully", signal));
    }

    @GetMapping("/{jobId}/responsiveness/measurement")
    public ResponseEntity<ApiResponse<ResponsivenessMeasurementDetailDto>> getJobResponsivenessMeasurement(
            @PathVariable Long jobId) {

        ResponsivenessMeasurementDetailDto detail = responsivenessSignalService.getDetailedMeasurement(jobId, null);
        return ResponseEntity.ok(ApiResponse.success("Job responsiveness measurement retrieved successfully", detail));
    }

    @GetMapping("/companies/{companyId}/responsiveness/measurement")
    public ResponseEntity<ApiResponse<ResponsivenessMeasurementDetailDto>> getCompanyResponsivenessMeasurement(
            @PathVariable Long companyId) {

        ResponsivenessMeasurementDetailDto detail = responsivenessSignalService.getDetailedMeasurement(null, companyId);
        return ResponseEntity.ok(ApiResponse.success("Company responsiveness measurement retrieved successfully", detail));
    }
}
