package com.hyrrapp.modules.support.workflow.controller;

import com.hyrrapp.modules.support.admin.dto.SupportAdminAuditLogDto;
import com.hyrrapp.modules.support.workflow.service.WorkflowConfigurationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/support/admin/configuration-audit")
@RequiredArgsConstructor
public class WorkflowAuditController {

    private final WorkflowConfigurationService workflowService;

    @GetMapping
    @PreAuthorize("@supportSecurity.canViewWorkflowConfiguration()")
    public ResponseEntity<List<SupportAdminAuditLogDto>> getAuditLogs(
            @RequestParam(required = false) String configId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String actor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String companyScope) {
        return ResponseEntity.ok(workflowService.getAuditLogs(configId, action, actor, page, size, companyScope));
    }
}

