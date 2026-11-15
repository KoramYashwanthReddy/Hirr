package com.hyrrapp.modules.support.requirements;

import com.hyrrapp.modules.support.requirements.dto.RequirementsSummaryDto;
import com.hyrrapp.modules.support.requirements.dto.RoadmapTraceabilityDto;
import com.hyrrapp.modules.support.requirements.dto.SupportRequirementDto;
import com.hyrrapp.modules.support.requirements.dto.SupportRolePermissionDto;
import com.hyrrapp.modules.support.requirements.dto.SupportWorkflowDto;
import com.hyrrapp.modules.support.requirements.dto.UpdateRequirementStatusRequest;
import com.hyrrapp.modules.support.requirements.entity.PermissionState;
import com.hyrrapp.modules.support.requirements.entity.RequirementCategory;
import com.hyrrapp.modules.support.requirements.entity.RequirementPriority;
import com.hyrrapp.modules.support.requirements.entity.RequirementStatus;
import com.hyrrapp.modules.support.requirements.entity.SupportRequirementEntity;
import com.hyrrapp.modules.support.requirements.entity.SupportRolePermissionEntity;
import com.hyrrapp.modules.support.requirements.entity.SupportWorkflowEntity;
import com.hyrrapp.modules.support.requirements.entity.WorkflowCategory;
import com.hyrrapp.modules.support.requirements.repository.SupportDecisionRegisterRepository;
import com.hyrrapp.modules.support.requirements.repository.SupportRequirementRepository;
import com.hyrrapp.modules.support.requirements.repository.SupportRolePermissionRepository;
import com.hyrrapp.modules.support.requirements.repository.SupportWorkflowRepository;
import com.hyrrapp.modules.support.requirements.service.impl.SupportRequirementsServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SupportRequirementsServiceTest {

    @Mock
    private SupportRequirementRepository requirementRepository;

    @Mock
    private SupportWorkflowRepository workflowRepository;

    @Mock
    private SupportRolePermissionRepository rolePermissionRepository;

    @Mock
    private SupportDecisionRegisterRepository decisionRegisterRepository;

    @InjectMocks
    private SupportRequirementsServiceImpl service;

    private SupportRequirementEntity sampleEntity;

    @BeforeEach
    void setUp() {
        sampleEntity = SupportRequirementEntity.builder()
                .id(1L)
                .reqId("SUP-FR-0001")
                .title("Customer Support Ticket Creation Portal")
                .description("Self-service support ticket submission")
                .category(RequirementCategory.FUNCTIONAL)
                .priority(RequirementPriority.MANDATORY)
                .status(RequirementStatus.APPROVED)
                .responsibleDomain("Customer Portal")
                .relevantActors("USER, CANDIDATE")
                .primaryModule("Module 21: Support Ticket Core Service")
                .acceptanceCriteria("[\"User can submit ticket\"]")
                .version(1)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("getSummaryMetrics returns counts and coverage percentages")
    void testGetSummaryMetrics() {
        when(requirementRepository.count()).thenReturn(14L);
        when(requirementRepository.countByCategory(RequirementCategory.FUNCTIONAL)).thenReturn(8L);
        when(requirementRepository.countByCategory(RequirementCategory.NON_FUNCTIONAL)).thenReturn(2L);
        when(requirementRepository.countByCategory(RequirementCategory.SECURITY)).thenReturn(2L);
        when(requirementRepository.countByCategory(RequirementCategory.BUSINESS_RULE)).thenReturn(2L);
        when(requirementRepository.countByCategory(RequirementCategory.WORKFLOW)).thenReturn(0L);

        when(requirementRepository.findAllByOrderByIdAsc()).thenReturn(List.of(sampleEntity));
        when(decisionRegisterRepository.count()).thenReturn(4L);
        when(decisionRegisterRepository.findByCategoryOrderByIdAsc(any())).thenReturn(Collections.emptyList());

        RequirementsSummaryDto summary = service.getSummaryMetrics();

        assertThat(summary.getTotalRequirements()).isEqualTo(14L);
        assertThat(summary.getFunctionalRequirements()).isEqualTo(8L);
        assertThat(summary.getNonFunctionalRequirements()).isEqualTo(2L);
        assertThat(summary.getSecurityRequirements()).isEqualTo(2L);
    }

    @Test
    @DisplayName("searchRequirements returns paginated DTOs")
    void testSearchRequirements() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<SupportRequirementEntity> entityPage = new PageImpl<>(List.of(sampleEntity), pageable, 1);
        when(requirementRepository.searchRequirements(
                eq(RequirementCategory.FUNCTIONAL), any(), any(), any(), any(), any(), eq(pageable)))
                .thenReturn(entityPage);

        Page<SupportRequirementDto> page = service.searchRequirements(
                RequirementCategory.FUNCTIONAL, null, null, null, null, null, pageable);

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent().get(0).getReqId()).isEqualTo("SUP-FR-0001");
        assertThat(page.getContent().get(0).getCategory()).isEqualTo(RequirementCategory.FUNCTIONAL);
    }

    @Test
    @DisplayName("getRequirementById returns entity when found by reqId")
    void testGetRequirementByIdFound() {
        when(requirementRepository.findByReqId("SUP-FR-0001")).thenReturn(Optional.of(sampleEntity));

        SupportRequirementDto dto = service.getRequirementById("SUP-FR-0001");

        assertThat(dto.getReqId()).isEqualTo("SUP-FR-0001");
        assertThat(dto.getTitle()).isEqualTo("Customer Support Ticket Creation Portal");
    }

    @Test
    @DisplayName("getRequirementById throws IllegalArgumentException when not found")
    void testGetRequirementByIdNotFound() {
        when(requirementRepository.findByReqId("invalid-id")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getRequirementById("invalid-id"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Requirement not found");
    }

    @Test
    @DisplayName("listWorkflows returns all or filtered workflows")
    void testListWorkflows() {
        SupportWorkflowEntity wf = SupportWorkflowEntity.builder()
                .id(1L)
                .workflowId("WF-CUST-USER-01")
                .title("Individual User Ticket Submission Journey")
                .category(WorkflowCategory.CUSTOMER_JOURNEY)
                .participatingRoles("USER, CANDIDATE")
                .steps("[\"Open form\", \"Submit\"]")
                .build();

        when(workflowRepository.findByCategoryOrderByIdAsc(WorkflowCategory.CUSTOMER_JOURNEY)).thenReturn(List.of(wf));

        List<SupportWorkflowDto> workflows = service.listWorkflows(WorkflowCategory.CUSTOMER_JOURNEY);

        assertThat(workflows).hasSize(1);
        assertThat(workflows.get(0).getWorkflowId()).isEqualTo("WF-CUST-USER-01");
    }

    @Test
    @DisplayName("listRolePermissions returns permissions list")
    void testListRolePermissions() {
        SupportRolePermissionEntity perm = SupportRolePermissionEntity.builder()
                .id(1L)
                .roleName("ROLE_USER")
                .roleType("EXISTING_HIRRAPP_ROLE")
                .domain("TICKET")
                .capability("CREATE_OWN")
                .permissionState(PermissionState.ALLOWED)
                .build();

        when(rolePermissionRepository.filterPermissions(any(), any(), any())).thenReturn(List.of(perm));

        List<SupportRolePermissionDto> perms = service.listRolePermissions(null, null, null);

        assertThat(perms).hasSize(1);
        assertThat(perms.get(0).getRoleName()).isEqualTo("ROLE_USER");
    }

    @Test
    @DisplayName("get120ModuleTraceability generates exact 24 phases and 120 modules")
    void testGet120ModuleTraceability() {
        RoadmapTraceabilityDto roadmap = service.get120ModuleTraceability();

        assertThat(roadmap.getTotalPhases()).isEqualTo(24);
        assertThat(roadmap.getTotalModules()).isEqualTo(120);
        assertThat(roadmap.getPhases()).hasSize(24);
        assertThat(roadmap.getPhases().get(0).getPhaseNumber()).isEqualTo(1);
        assertThat(roadmap.getPhases().get(0).getModules()).hasSize(5);
        assertThat(roadmap.getPhases().get(0).getModules().get(0).getModuleNumber()).isEqualTo(1);
        assertThat(roadmap.getPhases().get(0).getModules().get(1).getModuleNumber()).isEqualTo(2);
        assertThat(roadmap.getPhases().get(23).getModules().get(4).getModuleNumber()).isEqualTo(120);
    }

    @Test
    @DisplayName("updateRequirementStatus modifies requirement and persists update")
    void testUpdateRequirementStatus() {
        when(requirementRepository.findByReqId("SUP-FR-0001")).thenReturn(Optional.of(sampleEntity));
        when(requirementRepository.save(any(SupportRequirementEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UpdateRequirementStatusRequest req = new UpdateRequirementStatusRequest();
        req.setStatus(RequirementStatus.IMPLEMENTED);
        req.setReason("Completed implementation and verified");

        SupportRequirementDto updated = service.updateRequirementStatus("SUP-FR-0001", req, "qa-architect");

        assertThat(updated.getStatus()).isEqualTo(RequirementStatus.IMPLEMENTED);
        verify(requirementRepository).save(any(SupportRequirementEntity.class));
    }
}
