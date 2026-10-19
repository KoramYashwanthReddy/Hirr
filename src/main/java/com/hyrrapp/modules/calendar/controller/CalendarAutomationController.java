package com.hyrrapp.modules.calendar.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.service.CalendarAutomationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/api/v1/calendar/automations", "/api/calendar/automations"})
@RequiredArgsConstructor
public class CalendarAutomationController {

    private final CalendarAutomationService automationService;

    @GetMapping("/rules")
    public ResponseEntity<ApiResponse<List<CalendarAutomationRuleDto>>> listRules(
            @RequestParam(required = false) Long companyId,
            @RequestParam(required = false) String scope,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        List<CalendarAutomationRuleDto> rules = automationService.listRules(userDetails.getUsername(), companyId, scope);
        return ResponseEntity.ok(ApiResponse.success("Calendar automation rules retrieved successfully", rules));
    }

    @GetMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<CalendarAutomationRuleDto>> getRule(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarAutomationRuleDto rule = automationService.getRule(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar automation rule retrieved successfully", rule));
    }

    @PostMapping("/rules")
    public ResponseEntity<ApiResponse<CalendarAutomationRuleDto>> createRule(
            @Valid @RequestBody CreateCalendarAutomationRuleRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarAutomationRuleDto created = automationService.createRule(request, userDetails.getUsername());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Calendar automation rule created successfully", created));
    }

    @PutMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<CalendarAutomationRuleDto>> updateRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCalendarAutomationRuleRequest request,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarAutomationRuleDto updated = automationService.updateRule(id, request, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar automation rule updated successfully", updated));
    }

    @PatchMapping("/rules/{id}/toggle")
    public ResponseEntity<ApiResponse<CalendarAutomationRuleDto>> toggleRule(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarAutomationRuleDto toggled = automationService.toggleRule(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar automation rule state updated", toggled));
    }

    @DeleteMapping("/rules/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRule(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        automationService.deleteRule(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Calendar automation rule deleted successfully", null));
    }

    @PostMapping("/rules/validate")
    public ResponseEntity<ApiResponse<CalendarAutomationValidationResponse>> validateRule(
            @Valid @RequestBody CreateCalendarAutomationRuleRequest request
    ) {
        CalendarAutomationValidationResponse result = automationService.validateRule(request);
        return ResponseEntity.ok(ApiResponse.success("Rule configuration validated", result));
    }

    @PostMapping("/rules/preview")
    public ResponseEntity<ApiResponse<CalendarAutomationPreviewResponse>> previewRule(
            @RequestBody CalendarAutomationPreviewRequest request
    ) {
        CalendarAutomationPreviewResponse result = automationService.previewRule(request);
        return ResponseEntity.ok(ApiResponse.success("Rule preview completed", result));
    }

    @GetMapping("/executions")
    public ResponseEntity<ApiResponse<PageResponse<AutomationExecutionResponse>>> listExecutions(
            @RequestParam(required = false) Long ruleId,
            @RequestParam(required = false) ExecutionStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        Page<AutomationExecutionResponse> page = automationService.listExecutions(ruleId, status, pageable, userDetails.getUsername());
        PageResponse<AutomationExecutionResponse> response = PageResponse.<AutomationExecutionResponse>builder()
                .content(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .last(page.isLast())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Automation executions retrieved successfully", response));
    }

    @PostMapping("/executions/{id}/retry")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> retryExecution(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        AutomationExecutionResponse response = automationService.retryExecution(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Execution retry scheduled successfully", response));
    }

    @PostMapping("/executions/{id}/cancel")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> cancelExecution(
            @PathVariable Long id,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        AutomationExecutionResponse response = automationService.cancelExecution(id, userDetails.getUsername());
        return ResponseEntity.ok(ApiResponse.success("Execution cancelled successfully", response));
    }

    @GetMapping("/summary")
    public ResponseEntity<ApiResponse<CalendarAutomationSummaryDto>> getSummary(
            @RequestParam(required = false) Long companyId,
            @AuthenticationPrincipal UserDetails userDetails
    ) {
        CalendarAutomationSummaryDto summary = automationService.getSummary(userDetails.getUsername(), companyId);
        return ResponseEntity.ok(ApiResponse.success("Calendar automation summary retrieved successfully", summary));
    }

    @GetMapping("/catalog")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getCatalog() {
        Map<String, Object> catalog = automationService.getCatalog();
        return ResponseEntity.ok(ApiResponse.success("Calendar automation catalog retrieved successfully", catalog));
    }
}
