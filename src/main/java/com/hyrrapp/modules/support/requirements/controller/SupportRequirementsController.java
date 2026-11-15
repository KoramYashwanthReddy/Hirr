package com.hyrrapp.modules.support.requirements.controller;

import com.hyrrapp.modules.support.requirements.dto.RequirementsSummaryDto;
import com.hyrrapp.modules.support.requirements.dto.RoadmapTraceabilityDto;
import com.hyrrapp.modules.support.requirements.dto.SupportDecisionRegisterDto;
import com.hyrrapp.modules.support.requirements.dto.SupportRequirementDto;
import com.hyrrapp.modules.support.requirements.dto.SupportRolePermissionDto;
import com.hyrrapp.modules.support.requirements.dto.SupportWorkflowDto;
import com.hyrrapp.modules.support.requirements.dto.UpdateRequirementStatusRequest;
import com.hyrrapp.modules.support.requirements.entity.PermissionState;
import com.hyrrapp.modules.support.requirements.entity.RequirementCategory;
import com.hyrrapp.modules.support.requirements.entity.RequirementPriority;
import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
import com.hyrrapp.modules.support.requirements.entity.WorkflowCategory;
import com.hyrrapp.modules.support.requirements.service.SupportRequirementsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller exposing REST endpoints for HirrApp Enterprise Support Requirements
 * and End-to-End Workflow Specifications.
 *
 * All endpoints require ADMIN or SUPER_ADMIN authorization.
 */
@RestController
@RequestMapping("/api/v1/support/requirements")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class SupportRequirementsController {

    private final SupportRequirementsService requirementsService;

    @GetMapping("/summary")
    public ResponseEntity<RequirementsSummaryDto> getSummary() {
        return ResponseEntity.ok(requirementsService.getSummaryMetrics());
    }

    @GetMapping
    public ResponseEntity<Page<SupportRequirementDto>> searchRequirements(
            @RequestParam(required = false) RequirementCategory category,
            @RequestParam(required = false) RequirementPriority priority,
            @RequestParam(required = false) RequirementStatus status,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "reqId") String sortBy,
            @RequestParam(defaultValue = "ASC") String sortDir
    ) {
        Sort sort = sortDir.equalsIgnoreCase("DESC") ? Sort.by(sortBy).descending() : Sort.by(sortBy).ascending();
        Pageable pageable = PageRequest.of(page, size, sort);
        Page<SupportRequirementDto> result = requirementsService.searchRequirements(
                category, priority, status, role, module, query, pageable);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{reqId}")
    public ResponseEntity<SupportRequirementDto> getRequirementById(@PathVariable String reqId) {
        return ResponseEntity.ok(requirementsService.getRequirementById(reqId));
    }

    @GetMapping("/workflows")
    public ResponseEntity<List<SupportWorkflowDto>> getWorkflows(
            @RequestParam(required = false) WorkflowCategory category
    ) {
        return ResponseEntity.ok(requirementsService.listWorkflows(category));
    }

    @GetMapping("/workflows/{workflowId}")
    public ResponseEntity<SupportWorkflowDto> getWorkflowById(@PathVariable String workflowId) {
        return ResponseEntity.ok(requirementsService.getWorkflowById(workflowId));
    }

    @GetMapping("/role-permissions")
    public ResponseEntity<List<SupportRolePermissionDto>> getRolePermissions(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String domain,
            @RequestParam(required = false) PermissionState state
    ) {
        return ResponseEntity.ok(requirementsService.listRolePermissions(role, domain, state));
    }

    @GetMapping("/traceability")
    public ResponseEntity<RoadmapTraceabilityDto> getRoadmapTraceability() {
        return ResponseEntity.ok(requirementsService.get120ModuleTraceability());
    }

    @GetMapping("/decisions")
    public ResponseEntity<List<SupportDecisionRegisterDto>> getDecisions(
            @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(requirementsService.listDecisionRegister(status));
    }

    @PutMapping("/{reqId}/status")
    public ResponseEntity<SupportRequirementDto> updateStatus(
            @PathVariable String reqId,
            @Valid @RequestBody UpdateRequirementStatusRequest request,
            Authentication authentication
    ) {
        String actor = (authentication != null && authentication.getName() != null) ? authentication.getName() : "system";
        return ResponseEntity.ok(requirementsService.updateRequirementStatus(reqId, request, actor));
    }
}
