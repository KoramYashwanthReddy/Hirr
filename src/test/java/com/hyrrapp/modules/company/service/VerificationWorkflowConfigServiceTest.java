package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationWorkflowDefinition;
import com.hyrrapp.modules.company.entity.VerificationWorkflowVersion;
import com.hyrrapp.modules.company.repository.VerificationWorkflowDefinitionRepository;
import com.hyrrapp.modules.company.repository.VerificationWorkflowStageDefinitionRepository;
import com.hyrrapp.modules.company.repository.VerificationWorkflowVersionRepository;
import com.hyrrapp.modules.company.service.impl.VerificationWorkflowConfigServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class VerificationWorkflowConfigServiceTest {

    @Mock
    private VerificationWorkflowDefinitionRepository definitionRepository;

    @Mock
    private VerificationWorkflowVersionRepository versionRepository;

    @Mock
    private VerificationWorkflowStageDefinitionRepository stageDefinitionRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @Spy
    private WorkflowApplicabilityEvaluator applicabilityEvaluator = new WorkflowApplicabilityEvaluator();

    @InjectMocks
    private VerificationWorkflowConfigServiceImpl workflowConfigService;

    private List<WorkflowStageDefinitionDto> validStages;

    @BeforeEach
    void setUp() {
        validStages = new ArrayList<>();
        validStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("COMPANY_IDENTITY")
                .stageName("Company Identity")
                .displayOrder(1)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of())
                .build());

        validStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("BUSINESS_REGISTRATION")
                .stageName("Business Registration")
                .displayOrder(2)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of("COMPANY_IDENTITY"))
                .build());

        validStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("TAX_IDENTIFICATION")
                .stageName("Tax ID")
                .displayOrder(3)
                .isMandatory(false)
                .prerequisiteStageKeys(List.of("COMPANY_IDENTITY"))
                .build());
    }

    @Test
    @DisplayName("Valid workflow stages pass configuration validation")
    void testValidConfigurationPasses() {
        WorkflowValidationResultDto result = workflowConfigService.validateStageDefinitions(validStages);
        assertTrue(result.isValid(), "Valid configuration must pass validation");
        assertEquals(0, result.getErrors().size(), "There should be no errors");
        assertEquals(3, result.getStageCount());
        assertEquals(2, result.getMandatoryStageCount());
    }

    @Test
    @DisplayName("Duplicate stage keys are detected and rejected")
    void testDuplicateStageKeysRejected() {
        validStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("COMPANY_IDENTITY") // duplicate!
                .stageName("Duplicate Stage")
                .displayOrder(4)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of())
                .build());

        WorkflowValidationResultDto result = workflowConfigService.validateStageDefinitions(validStages);
        assertFalse(result.isValid(), "Duplicate keys must fail validation");
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Duplicate stage key")),
                "Error message should mention duplicate stage key");
    }

    @Test
    @DisplayName("Missing prerequisites are detected and rejected")
    void testMissingPrerequisiteRejected() {
        validStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("STAGE_X")
                .stageName("Stage X")
                .displayOrder(4)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of("NON_EXISTENT_STAGE"))
                .build());

        WorkflowValidationResultDto result = workflowConfigService.validateStageDefinitions(validStages);
        assertFalse(result.isValid(), "Non-existent prerequisites must fail validation");
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("non-existent prerequisite")),
                "Error should identify non-existent prerequisite");
    }

    @Test
    @DisplayName("Circular prerequisite dependencies are detected via topological analysis")
    void testCircularPrerequisitesRejected() {
        List<WorkflowStageDefinitionDto> circularStages = new ArrayList<>();
        // Stage A requires Stage B
        circularStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("STAGE_A")
                .stageName("Stage A")
                .displayOrder(1)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of("STAGE_B"))
                .build());

        // Stage B requires Stage A
        circularStages.add(WorkflowStageDefinitionDto.builder()
                .stageKey("STAGE_B")
                .stageName("Stage B")
                .displayOrder(2)
                .isMandatory(true)
                .prerequisiteStageKeys(List.of("STAGE_A"))
                .build());

        WorkflowValidationResultDto result = workflowConfigService.validateStageDefinitions(circularStages);
        assertFalse(result.isValid(), "Circular dependency must fail validation");
        assertTrue(result.getErrors().stream().anyMatch(e -> e.contains("Circular prerequisite dependency")),
                "Error must indicate circular dependency");
    }

    @Test
    @DisplayName("Published workflow versions cannot be modified (Immutability protection)")
    void testPublishedVersionCannotBeModified() {
        VerificationWorkflowVersion publishedVersion = VerificationWorkflowVersion.builder()
                .id(10L)
                .versionNumber(1)
                .status("PUBLISHED")
                .build();

        when(versionRepository.findById(10L)).thenReturn(Optional.of(publishedVersion));

        assertThrows(BadRequestException.class, () ->
                workflowConfigService.updateVersionStages(10L, validStages, "admin@hyrrapp.com"),
                "Modifying published version stages must throw BadRequestException");
    }

    @Test
    @DisplayName("Publishing draft version freezes it and updates active version on definition")
    void testPublishWorkflowVersion() {
        VerificationWorkflowDefinition def = VerificationWorkflowDefinition.builder()
                .id(1L)
                .workflowKey("STANDARD_TEST")
                .activeVersion(1)
                .build();

        VerificationWorkflowVersion draftVersion = VerificationWorkflowVersion.builder()
                .id(20L)
                .workflowDefinition(def)
                .versionNumber(2)
                .status("DRAFT")
                .stages(new ArrayList<>())
                .build();

        // Add valid stage to draft
        draftVersion.getStages().add(com.hyrrapp.modules.company.entity.VerificationWorkflowStageDefinition.builder()
                .stageKey("COMPANY_IDENTITY")
                .stageName("Identity")
                .displayOrder(1)
                .isMandatory(true)
                .prerequisitesJson("[]")
                .build());

        when(versionRepository.findById(20L)).thenReturn(Optional.of(draftVersion));

        PublishWorkflowVersionRequest req = PublishWorkflowVersionRequest.builder()
                .changeSummary("Production release v2")
                .makeActive(true)
                .build();

        workflowConfigService.publishWorkflowVersion(20L, req, "superadmin@hyrrapp.com");

        assertEquals("PUBLISHED", draftVersion.getStatus());
        assertEquals("superadmin@hyrrapp.com", draftVersion.getPublishedBy());
        assertNotNull(draftVersion.getPublishedAt());
        assertEquals(2, def.getActiveVersion());
        verify(versionRepository).save(draftVersion);
        verify(definitionRepository).save(def);
    }
}
