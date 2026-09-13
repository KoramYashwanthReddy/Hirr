package com.hyrrapp.modules.automation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.service.AutomationAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin/automations")
@RequiredArgsConstructor
public class AdminAutomationController {

    private final AutomationAdminService automationAdminService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AutomationRuleResponse>>> getAllRules() {
        List<AutomationRuleResponse> rules = automationAdminService.getAllRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> getRuleById(@PathVariable Long id) {
        AutomationRuleResponse rule = automationAdminService.getRuleById(id);
        return ResponseEntity.ok(ApiResponse.success(rule));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> createRule(@Valid @RequestBody AutomationRuleRequest request) {
        AutomationRuleResponse created = automationAdminService.createRule(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Automation rule created successfully", created));
    }

    @PostMapping("/{id}/enable")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> enableRule(@PathVariable Long id) {
        AutomationRuleResponse updated = automationAdminService.setRuleEnabled(id, true);
        return ResponseEntity.ok(ApiResponse.success("Automation rule enabled", updated));
    }

    @PostMapping("/{id}/disable")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> disableRule(@PathVariable Long id) {
        AutomationRuleResponse updated = automationAdminService.setRuleEnabled(id, false);
        return ResponseEntity.ok(ApiResponse.success("Automation rule disabled", updated));
    }

    @GetMapping("/executions")
    public ResponseEntity<ApiResponse<PageResponse<AutomationExecutionResponse>>> getExecutions(
            @RequestParam(required = false) ExecutionStatus status,
            @PageableDefault(size = 10) Pageable pageable) {
        PageResponse<AutomationExecutionResponse> executions = automationAdminService.getExecutions(status, pageable);
        return ResponseEntity.ok(ApiResponse.success(executions));
    }

    @PostMapping("/executions/{id}/retry")
    public ResponseEntity<ApiResponse<AutomationExecutionResponse>> retryExecution(@PathVariable Long id) {
        AutomationExecutionResponse response = automationAdminService.retryExecution(id);
        return ResponseEntity.ok(ApiResponse.success("Execution scheduled for retry", response));
    }
}
