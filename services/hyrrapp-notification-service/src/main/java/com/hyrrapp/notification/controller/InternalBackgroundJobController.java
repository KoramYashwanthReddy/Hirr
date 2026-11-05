package com.hyrrapp.notification.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.notification.dto.ScheduleJobRequest;
import com.hyrrapp.notification.dto.ScheduledJobResponse;
import com.hyrrapp.notification.service.BackgroundJobSchedulerService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Module 24: Internal microservice-to-microservice controller for scheduling background jobs and reminders.
 */
@Slf4j
@RestController
@RequestMapping({"/internal/background-jobs", "/internal/v1/background-jobs"})
@RequiredArgsConstructor
public class InternalBackgroundJobController {

    private final BackgroundJobSchedulerService schedulerService;

    @PostMapping("/schedule")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> scheduleJob(
            @Valid @RequestBody ScheduleJobRequest request
    ) {
        Long boundTenant = InternalTenantContext.getCompanyId();
        if (boundTenant != null && request.getTenantId() == null) {
            request.setTenantId(boundTenant);
        }

        ScheduledJobResponse response = schedulerService.scheduleJob(request);
        return ResponseEntity.ok(ApiResponse.success("Job scheduled successfully", response));
    }

    @PostMapping("/cancel-by-entity")
    public ResponseEntity<ApiResponse<Map<String, Object>>> cancelByEntity(
            @RequestParam String entityType,
            @RequestParam String entityId,
            @RequestParam(required = false) String reason
    ) {
        int cancelled = schedulerService.cancelJobsByBusinessEntity(
                entityType, entityId, reason != null ? reason : "Cancelled via internal service", "internal-service");
        return ResponseEntity.ok(ApiResponse.success("Entity background jobs cancelled successfully",
                Map.of("cancelledCount", cancelled)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ScheduledJobResponse>> getJobById(@PathVariable Long id) {
        ScheduledJobResponse response = schedulerService.getJobById(id);
        return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", response));
    }
}

