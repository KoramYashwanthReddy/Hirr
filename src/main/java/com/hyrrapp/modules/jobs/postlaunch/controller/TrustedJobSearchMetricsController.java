package com.hyrrapp.modules.jobs.postlaunch.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.jobs.postlaunch.dto.ImprovementSignalDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.PostLaunchMetricsSummaryDto;
import com.hyrrapp.modules.jobs.postlaunch.service.ImprovementSignalService;
import com.hyrrapp.modules.jobs.postlaunch.service.TrustedJobSearchMetricsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/jobs/metrics")
@RequiredArgsConstructor
public class TrustedJobSearchMetricsController {

    private final TrustedJobSearchMetricsService metricsService;
    private final ImprovementSignalService signalService;

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<PostLaunchMetricsSummaryDto>> getMetricsSummary(
            @RequestParam(value = "window", defaultValue = "LAST_24_HOURS") String window) {
        PostLaunchMetricsSummaryDto summary = metricsService.getMetricsSummary(window);
        return ResponseEntity.ok(ApiResponse.success("Post-launch metrics summary retrieved successfully", summary));
    }

    @GetMapping("/signals")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<List<ImprovementSignalDto>>> getActiveSignals() {
        List<ImprovementSignalDto> signals = signalService.evaluateSignals();
        return ResponseEntity.ok(ApiResponse.success("Active improvement signals evaluated successfully", signals));
    }
}

