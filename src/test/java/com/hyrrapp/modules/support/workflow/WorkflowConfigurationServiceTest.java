package com.hyrrapp.modules.support.workflow;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.admin.dto.SupportAdminAuditLogDto;
import com.hyrrapp.modules.support.workflow.dto.*;
import com.hyrrapp.modules.support.workflow.entity.SupportConfigurationVersionEntity;
import com.hyrrapp.modules.support.workflow.entity.SupportWorkflowConfigurationEntity;
import com.hyrrapp.modules.support.workflow.repository.SupportConfigurationVersionRepository;
import com.hyrrapp.modules.support.workflow.repository.SupportWorkflowConfigurationRepository;
import com.hyrrapp.modules.support.workflow.service.WorkflowConfigurationValidationService;
import com.hyrrapp.modules.support.workflow.service.impl.WorkflowConfigurationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkflowConfigurationServiceTest {

    @Mock
    private SupportWorkflowConfigurationRepository configurationRepository;

    @Mock
    private SupportConfigurationVersionRepository versionRepository;

    @Spy
    private WorkflowConfigurationValidationService validationService = new WorkflowConfigurationValidationService(new ObjectMapper());

    @InjectMocks
    private WorkflowConfigurationServiceImpl workflowService;

    private SupportWorkflowConfigurationEntity sampleConfig;
    private SupportConfigurationVersionEntity sampleVersion1;

    private final String validTicketPayload = """
            {
              "initialStatus": "OPEN",
              "allowedStatuses": ["OPEN", "PENDING_CUSTOMER", "RESOLVED", "CLOSED"],
              "autoClosePendingCustomerDays": 5,
              "reopenWindowDays": 14,
              "allowedTransitions": {
                "OPEN": ["PENDING_CUSTOMER", "RESOLVED"],
                "PENDING_CUSTOMER": ["OPEN", "RESOLVED"],
                "RESOLVED": ["CLOSED", "OPEN"],
                "CLOSED": []
              }
            }
            """;

    @BeforeEach
    void setUp() {
        sampleConfig = SupportWorkflowConfigurationEntity.builder()
                .id(1L)
                .configId("CFG-TICKET-LIFECYCLE-DEFAULT")
                .configType("TICKET_LIFECYCLE_WORKFLOW")
                .name("Default Ticket Lifecycle Workflow")
                .description("Lifecycle state machine")
                .scopeType("GLOBAL")
                .scopeId(null)
                .currentPublishedVersion(1)
                .draftRevision(2)
                .lifecycleState("DRAFT")
                .schemaVersion("1.0")
                .draftPayload(validTicketPayload)
                .createdBy("SYSTEM_BOOTSTRAP")
                .updatedBy("admin@hyrrapp.com")
                .createdAt(LocalDateTime.now().minusDays(3))
                .updatedAt(LocalDateTime.now())
                .build();

        sampleVersion1 = SupportConfigurationVersionEntity.builder()
                .id(1L)
                .versionId("VER-TICKET-LIFECYCLE-DEFAULT-1")
                .configId("CFG-TICKET-LIFECYCLE-DEFAULT")
                .versionNumber(1)
                .schemaVersion("1.0")
                .configurationPayload(validTicketPayload)
                .lifecycleState("PUBLISHED")
                .changeSummary("Initial baseline version")
                .diffSummary("Initial release")
                .publishedBy("SYSTEM_BOOTSTRAP")
                .publishedAt(LocalDateTime.now().minusDays(3))
                .previousVersionNumber(0)
                .build();
    }

    @Test
    @DisplayName("Overview: correctly aggregates KPI counts for configurations, versions, drafts, and audits")
    void testGetOverview() {
        when(configurationRepository.findAll()).thenReturn(List.of(sampleConfig));
        when(versionRepository.count()).thenReturn(1L);

        WorkflowAdminOverviewDto overview = workflowService.getOverview(null);

        assertNotNull(overview);
        assertEquals(1, overview.getTotalConfigurations());
        assertEquals(1, overview.getDraftConfigurations());
        assertEquals(1, overview.getTotalVersions());
    }

    @Test
    @DisplayName("Create Configuration: persists new configuration and records audit log")
    void testCreateConfiguration() {
        CreateWorkflowConfigurationRequest request = CreateWorkflowConfigurationRequest.builder()
                .configId("CFG-SEC-ROUTING-TIER3")
                .configType("SPECIALIST_ROUTING_WORKFLOW")
                .name("Tier-3 Security Routing")
                .description("Routes security incidents to tier-3 specialists")
                .scopeType("GLOBAL")
                .initialPayload("{\"algorithm\": \"WEIGHTED_MULTI_CRITERIA\", \"overloadThresholdPercent\": 85}")
                .build();

        when(configurationRepository.existsByConfigId("CFG-SEC-ROUTING-TIER3")).thenReturn(false);
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> {
                    SupportWorkflowConfigurationEntity entity = inv.getArgument(0);
                    entity.setId(2L);
                    return entity;
                });

        WorkflowConfigurationDto result = workflowService.createConfiguration(request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals("SPECIALIST_ROUTING_WORKFLOW", result.getConfigType());
        assertEquals("DRAFT", result.getLifecycleState());
        assertEquals(1, result.getDraftRevision());
        assertEquals(0, result.getCurrentPublishedVersion());

        List<SupportAdminAuditLogDto> logs = workflowService.getAuditLogs(result.getConfigId(), "CONFIG_CREATE", null, 0, 10, null);
        assertFalse(logs.isEmpty());
        assertEquals("CONFIG_CREATE", logs.get(0).getAction());
    }

    @Test
    @DisplayName("Update Draft: succeeds when expected revision matches and increments draft revision")
    void testUpdateDraftSuccess() {
        UpdateDraftConfigurationRequest request = UpdateDraftConfigurationRequest.builder()
                .expectedRevision(2)
                .payload("{\"autoCloseHours\": 96}")
                .changeDescription("Adjusted auto-close window")
                .build();

        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        WorkflowConfigurationDto result = workflowService.updateDraft("CFG-TICKET-LIFECYCLE-DEFAULT", request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(3, result.getDraftRevision());
        assertEquals("{\"autoCloseHours\": 96}", result.getDraftPayload());
        assertEquals("DRAFT", result.getLifecycleState());
    }

    @Test
    @DisplayName("Update Draft: throws 409 CONFLICT on revision mismatch (optimistic locking guard)")
    void testUpdateDraftConflict() {
        UpdateDraftConfigurationRequest staleRequest = UpdateDraftConfigurationRequest.builder()
                .expectedRevision(1) // Stale revision (current is 2)
                .payload("{\"autoCloseHours\": 48}")
                .build();

        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));

        assertThrows(ResponseStatusException.class, () ->
                workflowService.updateDraft("CFG-TICKET-LIFECYCLE-DEFAULT", staleRequest, "admin2@hyrrapp.com"));

        List<SupportAdminAuditLogDto> logs = workflowService.getAuditLogs("CFG-TICKET-LIFECYCLE-DEFAULT", "CONCURRENCY_CONFLICT", null, 0, 10, null);
        assertFalse(logs.isEmpty());
        assertEquals("CONCURRENCY_CONFLICT", logs.get(0).getAction());
    }

    @Test
    @DisplayName("Validate Draft: structural and semantic validation reports clean for valid payload")
    void testValidateDraftValid() {
        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ValidateConfigurationRequest request = ValidateConfigurationRequest.builder()
                .payload(validTicketPayload)
                .build();

        ConfigurationValidationResultDto result = workflowService.validateDraft("CFG-TICKET-LIFECYCLE-DEFAULT", request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertTrue(result.isValid());
        assertEquals(0, result.getErrorCount());
        assertEquals("VALIDATED", sampleConfig.getLifecycleState());
    }

    @Test
    @DisplayName("Validate Draft: rejects invalid JSON syntax with blocking errors")
    void testValidateDraftMalformedJson() {
        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ValidateConfigurationRequest invalidReq = ValidateConfigurationRequest.builder()
                .payload("{ broken json: true, ")
                .build();

        ConfigurationValidationResultDto result = workflowService.validateDraft("CFG-TICKET-LIFECYCLE-DEFAULT", invalidReq, "admin@hyrrapp.com");

        assertNotNull(result);
        assertFalse(result.isValid());
        assertTrue(result.getErrorCount() > 0);
        assertTrue(result.getIssues().stream().anyMatch(e -> "MALFORMED_JSON".equals(e.getErrorCode())));
    }

    @Test
    @DisplayName("Publish Configuration: creates new immutable version, supersedes old version, updates active pointer")
    void testPublishConfiguration() {
        sampleConfig.setDraftPayload(validTicketPayload);
        sampleConfig.setDraftRevision(2);
        sampleConfig.setCurrentPublishedVersion(1);

        PublishConfigurationRequest request = PublishConfigurationRequest.builder()
                .revision(2)
                .changeSummary("Production rollout of revised lifecycle thresholds")
                .build();

        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(versionRepository.findByConfigIdAndLifecycleState("CFG-TICKET-LIFECYCLE-DEFAULT", "PUBLISHED"))
                .thenReturn(List.of(sampleVersion1));
        when(versionRepository.findByConfigIdAndVersionNumber("CFG-TICKET-LIFECYCLE-DEFAULT", 1))
                .thenReturn(Optional.of(sampleVersion1));
        when(versionRepository.save(any(SupportConfigurationVersionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        PublishConfigurationResultDto result = workflowService.publishConfiguration("CFG-TICKET-LIFECYCLE-DEFAULT", request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(2, result.getVersionNumber());
        assertEquals("PUBLISHED", result.getLifecycleState());
        assertEquals(2, sampleConfig.getCurrentPublishedVersion());
        assertEquals("SUPERSEDED", sampleVersion1.getLifecycleState());
    }

    @Test
    @DisplayName("Compare Versions: computes field differences and masks sensitive tokens")
    void testCompareVersionsWithMasking() {
        String payloadV1 = """
                {
                  "apiKey": "super-secret-key-12345",
                  "threshold": 80,
                  "featureEnabled": true
                }
                """;

        String payloadV2 = """
                {
                  "apiKey": "super-secret-key-99999",
                  "threshold": 95,
                  "featureEnabled": true,
                  "newProperty": "active"
                }
                """;

        SupportConfigurationVersionEntity v1 = SupportConfigurationVersionEntity.builder()
                .versionNumber(1)
                .configurationPayload(payloadV1)
                .build();

        SupportConfigurationVersionEntity v2 = SupportConfigurationVersionEntity.builder()
                .versionNumber(2)
                .configurationPayload(payloadV2)
                .build();

        when(configurationRepository.findByConfigId("CFG-TEST")).thenReturn(Optional.of(sampleConfig));
        when(versionRepository.findByConfigIdAndVersionNumber("CFG-TEST", 1)).thenReturn(Optional.of(v1));
        when(versionRepository.findByConfigIdAndVersionNumber("CFG-TEST", 2)).thenReturn(Optional.of(v2));

        VersionComparisonResultDto diff = workflowService.compareVersions("CFG-TEST", 1, 2);

        assertNotNull(diff);
        assertEquals(1, diff.getAdditionsCount());
        assertEquals(2, diff.getModificationsCount());

        // Verify sensitive token masking
        Optional<FieldDifferenceDto> apiKeyDiff = diff.getDifferences().stream()
                .filter(d -> "apiKey".equals(d.getFieldPath()))
                .findFirst();
        assertTrue(apiKeyDiff.isPresent());
        assertTrue(apiKeyDiff.get().isSensitive());
        assertEquals("********", apiKeyDiff.get().getOldValue());
        assertEquals("********", apiKeyDiff.get().getNewValue());
    }

    @Test
    @DisplayName("Restore Version: controlled restoration creates a new incremented version")
    void testRestoreVersionAsNewPublishedVersion() {
        sampleConfig.setCurrentPublishedVersion(1);
        RestoreVersionRequest request = RestoreVersionRequest.builder()
                .sourceVersionNumber(1)
                .publishImmediately(true)
                .justification("Emergency rollback to known-good baseline")
                .build();

        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(versionRepository.findByConfigIdAndVersionNumber("CFG-TICKET-LIFECYCLE-DEFAULT", 1))
                .thenReturn(Optional.of(sampleVersion1));
        when(versionRepository.findByConfigIdAndLifecycleState("CFG-TICKET-LIFECYCLE-DEFAULT", "PUBLISHED"))
                .thenReturn(List.of(sampleVersion1));
        when(versionRepository.save(any(SupportConfigurationVersionEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RestoreVersionResultDto result = workflowService.restoreVersion("CFG-TICKET-LIFECYCLE-DEFAULT", request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals(2, result.getResultingVersionNumber());
        assertTrue(result.isPublished());
        assertEquals("PUBLISHED", result.getLifecycleState());

        List<SupportAdminAuditLogDto> logs = workflowService.getAuditLogs("CFG-TICKET-LIFECYCLE-DEFAULT", "CONFIG_RESTORE", null, 0, 10, null);
        assertFalse(logs.isEmpty());
        assertEquals("CONFIG_RESTORE", logs.get(0).getAction());
    }

    @Test
    @DisplayName("Restore Version: controlled restoration to working draft revision")
    void testRestoreVersionAsWorkingDraft() {
        RestoreVersionRequest request = RestoreVersionRequest.builder()
                .sourceVersionNumber(1)
                .publishImmediately(false)
                .justification("Base new experiments on version 1 snapshot")
                .build();

        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(versionRepository.findByConfigIdAndVersionNumber("CFG-TICKET-LIFECYCLE-DEFAULT", 1))
                .thenReturn(Optional.of(sampleVersion1));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        RestoreVersionResultDto result = workflowService.restoreVersion("CFG-TICKET-LIFECYCLE-DEFAULT", request, "admin@hyrrapp.com");

        assertNotNull(result);
        assertFalse(result.isPublished());
        assertEquals(3, result.getNewDraftRevision());
        assertEquals("DRAFT", result.getLifecycleState());
    }

    @Test
    @DisplayName("Archive Configuration: marks configuration and active versions ARCHIVED")
    void testArchiveConfiguration() {
        when(configurationRepository.findByConfigId("CFG-TICKET-LIFECYCLE-DEFAULT"))
                .thenReturn(Optional.of(sampleConfig));
        when(versionRepository.findByConfigIdAndLifecycleState("CFG-TICKET-LIFECYCLE-DEFAULT", "PUBLISHED"))
                .thenReturn(List.of(sampleVersion1));
        when(configurationRepository.save(any(SupportWorkflowConfigurationEntity.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        WorkflowConfigurationDto result = workflowService.archiveConfiguration("CFG-TICKET-LIFECYCLE-DEFAULT", "admin@hyrrapp.com");

        assertNotNull(result);
        assertEquals("ARCHIVED", result.getLifecycleState());
        assertEquals("ARCHIVED", sampleVersion1.getLifecycleState());

        List<SupportAdminAuditLogDto> logs = workflowService.getAuditLogs("CFG-TICKET-LIFECYCLE-DEFAULT", "CONFIG_ARCHIVE", null, 0, 10, null);
        assertFalse(logs.isEmpty());
        assertEquals("CONFIG_ARCHIVE", logs.get(0).getAction());
    }
}

