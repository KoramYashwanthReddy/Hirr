package com.hyrrapp.modules.support.requirements.service;

import com.hyrrapp.modules.support.requirements.dto.*;
import com.hyrrapp.modules.support.requirements.entity.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface SupportRequirementsService {

    RequirementsSummaryDto getSummaryMetrics();

    Page<SupportRequirementDto> searchRequirements(
            RequirementCategory category,
            RequirementPriority priority,
            RequirementStatus status,
            String role,
            String module,
            String query,
            Pageable pageable
    );

    SupportRequirementDto getRequirementById(String reqId);

    List<SupportWorkflowDto> listWorkflows(WorkflowCategory category);

    SupportWorkflowDto getWorkflowById(String workflowId);

    List<SupportRolePermissionDto> listRolePermissions(String role, String domain, PermissionState state);

    RoadmapTraceabilityDto get120ModuleTraceability();

    List<SupportDecisionRegisterDto> listDecisionRegister(String status);

    SupportRequirementDto updateRequirementStatus(String reqId, UpdateRequirementStatusRequest request, String actor);
}

