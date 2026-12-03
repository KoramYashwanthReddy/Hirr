package com.hyrrapp.modules.featureflag.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.featureflag.dto.*;
import com.hyrrapp.modules.featureflag.entity.ScheduleOperationType;
import com.hyrrapp.modules.featureflag.entity.ScheduleStatus;
import com.hyrrapp.modules.featureflag.service.FeatureScheduleService;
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
@RequestMapping({"/api/v1/system-roles/feature-schedules", "/api/system-admin/feature-schedules", "/api/super-admin/feature-schedules"})
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
@RequiredArgsConstructor
public class SuperAdminFeatureScheduleController {

    private final FeatureScheduleService scheduleService;

    @GetMapping
    public ResponseEntity<ApiResponse<PageResponse<FeatureScheduleResponse>>> getSchedules(
            @RequestParam(required = false) Long featureFlagId,
            @RequestParam(required = false) Long environmentId,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "scheduledTime") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDirection
    ) {
        if (page < 0) page = 0;
        if (size <= 0) size = 10;
        if (size > 100) size = 100;

        ScheduleStatus statusEnum = null;
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            try {
                statusEnum = ScheduleStatus.valueOf(status.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        ScheduleOperationType operationEnum = null;
        if (operationType != null && !operationType.isBlank() && !"ALL".equalsIgnoreCase(operationType)) {
            try {
                operationEnum = ScheduleOperationType.valueOf(operationType.trim().toUpperCase());
            } catch (IllegalArgumentException ignored) {}
        }

        Sort.Direction direction = "ASC".equalsIgnoreCase(sortDirection) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortBy));

        PageResponse<FeatureScheduleResponse> result = scheduleService.getSchedules(
                featureFlagId,
                environmentId,
                statusEnum,
                operationEnum,
                search,
                pageable
        );

        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<FeatureScheduleResponse>> createSchedule(
            @Valid @RequestBody CreateFeatureScheduleRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long actorId = userPrincipal != null ? userPrincipal.getId() : null;
        String actorEmail = userPrincipal != null ? userPrincipal.getEmail() : "SUPER_ADMIN";

        FeatureScheduleResponse response = scheduleService.createSchedule(request, actorId, actorEmail);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feature schedule created successfully", response));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<FeatureScheduleStatsResponse>> getSummary() {
        FeatureScheduleStatsResponse stats = scheduleService.getScheduleStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
    }

    @GetMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<FeatureScheduleResponse>> getScheduleById(@PathVariable Long scheduleId) {
        FeatureScheduleResponse response = scheduleService.getScheduleById(scheduleId);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    @PutMapping("/{scheduleId}")
    public ResponseEntity<ApiResponse<FeatureScheduleResponse>> updateSchedule(
            @PathVariable Long scheduleId,
            @Valid @RequestBody UpdateFeatureScheduleRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long actorId = userPrincipal != null ? userPrincipal.getId() : null;
        String actorEmail = userPrincipal != null ? userPrincipal.getEmail() : "SUPER_ADMIN";

        FeatureScheduleResponse response = scheduleService.updateSchedule(scheduleId, request, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature schedule updated successfully", response));
    }

    @PostMapping("/{scheduleId}/cancel")
    public ResponseEntity<ApiResponse<FeatureScheduleResponse>> cancelSchedule(
            @PathVariable Long scheduleId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long actorId = userPrincipal != null ? userPrincipal.getId() : null;
        String actorEmail = userPrincipal != null ? userPrincipal.getEmail() : "SUPER_ADMIN";

        FeatureScheduleResponse response = scheduleService.cancelSchedule(scheduleId, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature schedule cancelled successfully", response));
    }

    @PostMapping("/{scheduleId}/retry")
    public ResponseEntity<ApiResponse<FeatureScheduleResponse>> retrySchedule(
            @PathVariable Long scheduleId,
            @AuthenticationPrincipal UserPrincipal userPrincipal
    ) {
        Long actorId = userPrincipal != null ? userPrincipal.getId() : null;
        String actorEmail = userPrincipal != null ? userPrincipal.getEmail() : "SUPER_ADMIN";

        FeatureScheduleResponse response = scheduleService.retrySchedule(scheduleId, actorId, actorEmail);
        return ResponseEntity.ok(ApiResponse.success("Feature schedule retry executed", response));
    }

    @GetMapping("/{scheduleId}/history")
    public ResponseEntity<ApiResponse<List<FeatureScheduleHistoryResponse>>> getScheduleHistory(
            @PathVariable Long scheduleId
    ) {
        List<FeatureScheduleHistoryResponse> history = scheduleService.getScheduleHistory(scheduleId);
        return ResponseEntity.ok(ApiResponse.success(history));
    }
}
