package com.hyrrapp.modules.automation.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.automation.dto.AutomationExecutionResponse;
import com.hyrrapp.modules.automation.dto.AutomationRuleRequest;
import com.hyrrapp.modules.automation.dto.AutomationRuleResponse;
import com.hyrrapp.modules.automation.dto.AutomationStatsDto;
import com.hyrrapp.modules.automation.enums.ExecutionStatus;
import com.hyrrapp.modules.automation.service.AutomationAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;

@RestController
@RequestMapping({"/api/v1/system-roles/automations", "/api/system-admin/automations", "/api/admin/automations", "/api/admin/automation", "/api/app/admin/automations", "/api/app/admin/automation", "/api/super-admin/automations", "/api/super-admin/automation", "/api/super-admin/automation/rules", "/api/superadmin/automations", "/api/superadmin/automation"})
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'SYSTEM_ADMIN', 'ADMIN')")
public class AdminAutomationController {

    private final AutomationAdminService automationAdminService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AutomationRuleResponse>>> getAllRules() {
        List<AutomationRuleResponse> rules = automationAdminService.getAllRules();
        return ResponseEntity.ok(ApiResponse.success(rules));
    }

    @GetMapping("/stats")
    public ResponseEntity<ApiResponse<AutomationStatsDto>> getAutomationStats() {
        AutomationStatsDto stats = automationAdminService.getAutomationStats();
        return ResponseEntity.ok(ApiResponse.success(stats));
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

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> updateRule(@PathVariable Long id, @Valid @RequestBody AutomationRuleRequest request) {
        AutomationRuleResponse updated = automationAdminService.updateRule(id, request);
        return ResponseEntity.ok(ApiResponse.success("Automation rule updated successfully", updated));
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

    @PostMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<AutomationRuleResponse>> toggleRuleStatus(@PathVariable Long id) {
        AutomationRuleResponse updated = automationAdminService.toggleRuleStatus(id);
        return ResponseEntity.ok(ApiResponse.success("Automation rule status toggled", updated));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteRule(@PathVariable Long id) {
        automationAdminService.deleteRule(id);
        return ResponseEntity.ok(ApiResponse.success("Automation rule deleted successfully", null));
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
