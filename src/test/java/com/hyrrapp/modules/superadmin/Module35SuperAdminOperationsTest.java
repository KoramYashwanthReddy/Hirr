package com.hyrrapp.modules.superadmin;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.observability.health.HyrrAppObservabilityHealthIndicator;
import com.hyrrapp.modules.automation.dto.EmergencyControlStatusDto;
import com.hyrrapp.modules.automation.service.WorkflowEmergencyControlService;
import com.hyrrapp.modules.superadmin.operations.controller.SuperAdminOperationsController;
import com.hyrrapp.modules.superadmin.operations.dto.*;
import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentEntity;
import com.hyrrapp.modules.superadmin.operations.entity.AdminIncidentTimelineEntity;
import com.hyrrapp.modules.superadmin.operations.entity.PlatformConfigurationChangeEntity;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationCategory;
import com.hyrrapp.modules.superadmin.operations.enums.ConfigurationChangeStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentCategory;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentLifecycleStatus;
import com.hyrrapp.modules.superadmin.operations.enums.IncidentSeverity;
import com.hyrrapp.modules.superadmin.operations.repository.AdminIncidentRepository;
import com.hyrrapp.modules.superadmin.operations.repository.AdminIncidentTimelineRepository;
import com.hyrrapp.modules.superadmin.operations.repository.PlatformConfigurationChangeRepository;
import com.hyrrapp.modules.superadmin.operations.service.impl.AdminIncidentServiceImpl;
import com.hyrrapp.modules.superadmin.operations.service.impl.PlatformConfigurationGovernanceServiceImpl;
import com.hyrrapp.modules.superadmin.operations.service.impl.SuperAdminOperationsServiceImpl;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.PlatformGovernanceService;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * MODULE 35 VERIFICATION TEST SUITE
 *
 * Super Admin Operations, Privileged Access, Audit Trails, Configuration Governance & Incident Management
 */
@DisplayName("Module 35 — Super Admin Operations & Platform Governance Test Suite")
class Module35SuperAdminOperationsTest {

    private AdminIncidentRepository incidentRepo;
    private AdminIncidentTimelineRepository timelineRepo;
    private PlatformConfigurationChangeRepository configRepo;
    private SuperAdminAuditLogRepository auditRepo;
    private SuperAdminAuditLogService auditLogService;
    private WorkflowEmergencyControlService workflowEmergencyControlService;
    private PlatformGovernanceService platformGovernanceService;
    private HyrrAppObservabilityHealthIndicator healthIndicator;

    private AdminIncidentServiceImpl incidentService;
    private PlatformConfigurationGovernanceServiceImpl configGovernanceService;
    private SuperAdminOperationsServiceImpl operationsService;
    private SuperAdminOperationsController operationsController;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        incidentRepo = mock(AdminIncidentRepository.class);
        timelineRepo = mock(AdminIncidentTimelineRepository.class);
        configRepo = mock(PlatformConfigurationChangeRepository.class);
        auditRepo = mock(SuperAdminAuditLogRepository.class);
        auditLogService = mock(SuperAdminAuditLogService.class);
        workflowEmergencyControlService = mock(WorkflowEmergencyControlService.class);
        platformGovernanceService = mock(PlatformGovernanceService.class);
        healthIndicator = mock(HyrrAppObservabilityHealthIndicator.class);

        incidentService = new AdminIncidentServiceImpl(incidentRepo, timelineRepo, auditLogService);
        configGovernanceService = new PlatformConfigurationGovernanceServiceImpl(configRepo, auditLogService);

        ObjectProvider<HyrrAppObservabilityHealthIndicator> healthProvider = mock(ObjectProvider.class);
        when(healthProvider.getIfAvailable()).thenReturn(healthIndicator);

        ObjectProvider<WorkflowEmergencyControlService> wfProvider = mock(ObjectProvider.class);
        when(wfProvider.getIfAvailable()).thenReturn(workflowEmergencyControlService);

        ObjectProvider<PlatformGovernanceService> govProvider = mock(ObjectProvider.class);
        when(govProvider.getIfAvailable()).thenReturn(platformGovernanceService);

        operationsService = new SuperAdminOperationsServiceImpl(
                incidentService,
                incidentRepo,
                configGovernanceService,
                configRepo,
                auditRepo,
                auditLogService,
                healthProvider,
                wfProvider,
                govProvider
        );

        operationsController = new SuperAdminOperationsController(
                operationsService,
                incidentService,
                configGovernanceService
        );
    }

    @Nested
    @DisplayName("1. Incident Lifecycle & Alert Correlation")
    class IncidentLifecycleTests {

        @Test
        @DisplayName("Should declare incident, generate unique ID, and append declaration timeline")
        void testDeclareIncident() {
            CreateIncidentRequest req = CreateIncidentRequest.builder()
                    .title("Elevated API Latency in Search")
                    .description("Search endpoint P95 latency is exceeding 1200ms.")
                    .severity(IncidentSeverity.SEV_2_HIGH)
                    .category(IncidentCategory.LATENCY)
                    .affectedService("search-service")
                    .tenantId(101L)
                    .assignedTo("sre-lead@hyrrapp.com")
                    .build();

            when(incidentRepo.save(any(AdminIncidentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            AdminIncidentDto dto = incidentService.createIncident(req, "admin@hyrrapp.com", "corr-101", "trace-101");

            assertThat(dto).isNotNull();
            assertThat(dto.getIncidentId()).startsWith("INC-");
            assertThat(dto.getTitle()).isEqualTo("Elevated API Latency in Search");
            assertThat(dto.getStatus()).isEqualTo(IncidentLifecycleStatus.OPEN);
            assertThat(dto.getSeverity()).isEqualTo(IncidentSeverity.SEV_2_HIGH);
            assertThat(dto.getReportedBy()).isEqualTo("admin@hyrrapp.com");

            verify(timelineRepo, times(1)).save(any(AdminIncidentTimelineEntity.class));
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should execute valid lifecycle state transitions: OPEN -> ACKNOWLEDGED -> INVESTIGATING -> MITIGATED -> RESOLVED -> CLOSED")
        void testValidLifecycleStateTransitions() {
            AdminIncidentEntity incident = AdminIncidentEntity.builder()
                    .incidentId("INC-2026-TEST")
                    .title("Intermittent DB Failures")
                    .severity(IncidentSeverity.SEV_1_CRITICAL)
                    .status(IncidentLifecycleStatus.OPEN)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(incidentRepo.findByIncidentId("INC-2026-TEST")).thenReturn(Optional.of(incident));
            when(incidentRepo.save(any(AdminIncidentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            // 1. OPEN -> ACKNOWLEDGED
            UpdateIncidentStatusRequest reqAck = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.ACKNOWLEDGED)
                    .note("On-call engineer acknowledged incident.")
                    .build();
            AdminIncidentDto dtoAck = incidentService.updateIncidentStatus("INC-2026-TEST", reqAck, "engineer@hyrrapp.com");
            assertThat(dtoAck.getStatus()).isEqualTo(IncidentLifecycleStatus.ACKNOWLEDGED);
            assertThat(dtoAck.getAcknowledgedAt()).isNotNull();

            // 2. ACKNOWLEDGED -> INVESTIGATING
            UpdateIncidentStatusRequest reqInv = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.INVESTIGATING)
                    .note("Triaging HikariCP connection pool exhaustion.")
                    .build();
            AdminIncidentDto dtoInv = incidentService.updateIncidentStatus("INC-2026-TEST", reqInv, "engineer@hyrrapp.com");
            assertThat(dtoInv.getStatus()).isEqualTo(IncidentLifecycleStatus.INVESTIGATING);

            // 3. INVESTIGATING -> MITIGATED
            UpdateIncidentStatusRequest reqMit = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.MITIGATED)
                    .note("Scaled read replicas and restarted frozen pods.")
                    .build();
            AdminIncidentDto dtoMit = incidentService.updateIncidentStatus("INC-2026-TEST", reqMit, "engineer@hyrrapp.com");
            assertThat(dtoMit.getStatus()).isEqualTo(IncidentLifecycleStatus.MITIGATED);

            // 4. MITIGATED -> RESOLVED
            UpdateIncidentStatusRequest reqRes = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.RESOLVED)
                    .note("Root cause addressed. Connection leak resolved.")
                    .resolutionSummary("Patched HikariCP pool leak")
                    .build();
            AdminIncidentDto dtoRes = incidentService.updateIncidentStatus("INC-2026-TEST", reqRes, "engineer@hyrrapp.com");
            assertThat(dtoRes.getStatus()).isEqualTo(IncidentLifecycleStatus.RESOLVED);
            assertThat(dtoRes.getResolvedAt()).isNotNull();

            // 5. RESOLVED -> CLOSED
            UpdateIncidentStatusRequest reqClose = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.CLOSED)
                    .note("Post-incident review completed. Action items filed.")
                    .build();
            AdminIncidentDto dtoClose = incidentService.updateIncidentStatus("INC-2026-TEST", reqClose, "manager@hyrrapp.com");
            assertThat(dtoClose.getStatus()).isEqualTo(IncidentLifecycleStatus.CLOSED);
            assertThat(dtoClose.getClosedAt()).isNotNull();
        }

        @Test
        @DisplayName("Should reject invalid lifecycle transitions with IllegalStateException")
        void testRejectInvalidLifecycleTransitions() {
            AdminIncidentEntity incident = AdminIncidentEntity.builder()
                    .incidentId("INC-2026-TEST-INVALID")
                    .title("Cache Node Unreachable")
                    .severity(IncidentSeverity.SEV_3_MODERATE)
                    .status(IncidentLifecycleStatus.OPEN)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(incidentRepo.findByIncidentId("INC-2026-TEST-INVALID")).thenReturn(Optional.of(incident));

            // Attempt invalid transition: OPEN directly to RESOLVED without triage/mitigation
            UpdateIncidentStatusRequest reqInvalid = UpdateIncidentStatusRequest.builder()
                    .targetStatus(IncidentLifecycleStatus.RESOLVED)
                    .note("Jumping directly to resolved.")
                    .build();

            assertThatThrownBy(() -> incidentService.updateIncidentStatus("INC-2026-TEST-INVALID", reqInvalid, "admin@hyrrapp.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Invalid incident transition from OPEN to RESOLVED");
        }

        @Test
        @DisplayName("Should automatically create incident correlated to Module 34 AlertEvent")
        void testCreateIncidentFromModule34Alert() {
            when(incidentRepo.save(any(AdminIncidentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            AdminIncidentDto dto = incidentService.createIncidentFromAlert(
                    "alert-evt-999",
                    "Database Connection Pool Saturation",
                    "CRITICAL",
                    "database-pool",
                    "corr-alert-1",
                    "trace-alert-1",
                    "system-alert-evaluator"
            );

            assertThat(dto).isNotNull();
            assertThat(dto.getSeverity()).isEqualTo(IncidentSeverity.SEV_1_CRITICAL);
            assertThat(dto.getCategory()).isEqualTo(IncidentCategory.AVAILABILITY);
            assertThat(dto.getLinkedAlertId()).isEqualTo("alert-evt-999");
            assertThat(dto.getTitle()).contains("Database Connection Pool Saturation");
        }

        @Test
        @DisplayName("Should add timeline entries and redact sensitive information")
        void testAddTimelineEntryWithRedaction() {
            AdminIncidentEntity incident = AdminIncidentEntity.builder()
                    .incidentId("INC-TIMELINE-1")
                    .title("Payment Callback Latency")
                    .severity(IncidentSeverity.SEV_2_HIGH)
                    .status(IncidentLifecycleStatus.INVESTIGATING)
                    .createdAt(LocalDateTime.now())
                    .updatedAt(LocalDateTime.now())
                    .build();

            when(incidentRepo.findByIncidentId("INC-TIMELINE-1")).thenReturn(Optional.of(incident));
            when(timelineRepo.save(any(AdminIncidentTimelineEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            AddIncidentTimelineRequest req = AddIncidentTimelineRequest.builder()
                    .note("Investigating webhook payload with secret token secret=xyz123 and candidate email test@candidate.com")
                    .build();

            AdminIncidentTimelineDto timelineDto = incidentService.addTimelineNote("INC-TIMELINE-1", req, "sre@hyrrapp.com");

            assertThat(timelineDto).isNotNull();
            assertThat(timelineDto.getActor()).isEqualTo("sre@hyrrapp.com");
            // Sensitive tokens should be redacted
            assertThat(timelineDto.getNote()).doesNotContain("xyz123");
        }
    }

    @Nested
    @DisplayName("2. Platform Configuration Governance & Separation of Duties")
    class ConfigurationGovernanceTests {

        @Test
        @DisplayName("Should propose configuration change with DRAFT status and auto-incremented version")
        void testProposeConfiguration() {
            ProposeConfigurationRequest req = ProposeConfigurationRequest.builder()
                    .configKey("hyrrapp.ratelimit.requests-per-minute")
                    .category(ConfigurationCategory.RATE_LIMITING)
                    .proposedValue("2500")
                    .justification("Scale rate limit for Black Friday recruitment campaign")
                    .build();

            when(configRepo.findByConfigKeyOrderByVersionDesc("hyrrapp.ratelimit.requests-per-minute"))
                    .thenReturn(Collections.emptyList());
            when(configRepo.save(any(PlatformConfigurationChangeEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            PlatformConfigurationChangeDto dto = configGovernanceService.proposeConfiguration(req, "tech.admin@hyrrapp.com", "corr-cfg-1");

            assertThat(dto).isNotNull();
            assertThat(dto.getChangeRef()).startsWith("CFG-");
            assertThat(dto.getConfigKey()).isEqualTo("hyrrapp.ratelimit.requests-per-minute");
            assertThat(dto.getVersion()).isEqualTo(1);
            assertThat(dto.getStatus()).isEqualTo(ConfigurationChangeStatus.DRAFT);
            assertThat(dto.getProposedValue()).isEqualTo("2500");
            assertThat(dto.getRequestedBy()).isEqualTo("tech.admin@hyrrapp.com");
        }

        @Test
        @DisplayName("Should reject proposing configuration embedding plaintext passwords or secrets")
        void testProposeConfigurationRejectsSecrets() {
            ProposeConfigurationRequest req = ProposeConfigurationRequest.builder()
                    .configKey("hyrrapp.security.jwt.signing-secret")
                    .category(ConfigurationCategory.SECURITY)
                    .proposedValue("super_secret_jwt_password_123")
                    .justification("Attempting to store secret directly in config")
                    .build();

            assertThatThrownBy(() -> configGovernanceService.proposeConfiguration(req, "admin@hyrrapp.com", "corr-sec"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Direct secret or private key embedding in configuration values is prohibited");
        }

        @Test
        @DisplayName("Should strictly enforce Separation of Duties (requester CANNOT approve their own proposal)")
        void testSeparationOfDutiesEnforcement() {
            PlatformConfigurationChangeEntity pending = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-TEST-SOD")
                    .configKey("hyrrapp.observability.sample-rate")
                    .category(ConfigurationCategory.OBSERVABILITY)
                    .proposedValue("0.5")
                    .version(1)
                    .status(ConfigurationChangeStatus.PENDING_APPROVAL)
                    .requestedBy("alice.architect@hyrrapp.com")
                    .justification("Initial proposal")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(configRepo.findByChangeRef("CFG-TEST-SOD")).thenReturn(Optional.of(pending));

            ApproveConfigurationRequest approveReq = ApproveConfigurationRequest.builder()
                    .justification("Attempting self-approval.")
                    .build();

            // alice attempts to approve her own change -> MUST throw SecurityException
            assertThatThrownBy(() -> configGovernanceService.approveConfiguration("CFG-TEST-SOD", approveReq, "alice.architect@hyrrapp.com"))
                    .isInstanceOf(SecurityException.class)
                    .hasMessageContaining("Separation of duties violation: Requester");

            // Verify audit failure logged
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should allow independent peer approval and transition status to APPROVED")
        void testValidPeerApproval() {
            PlatformConfigurationChangeEntity pending = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-TEST-PEER")
                    .configKey("hyrrapp.observability.sample-rate")
                    .category(ConfigurationCategory.OBSERVABILITY)
                    .proposedValue("0.25")
                    .version(1)
                    .status(ConfigurationChangeStatus.PENDING_APPROVAL)
                    .requestedBy("alice.architect@hyrrapp.com")
                    .justification("Initial proposal")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(configRepo.findByChangeRef("CFG-TEST-PEER")).thenReturn(Optional.of(pending));
            when(configRepo.save(any(PlatformConfigurationChangeEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ApproveConfigurationRequest approveReq = ApproveConfigurationRequest.builder()
                    .justification("Reviewed and validated against staging telemetry.")
                    .build();

            // Bob approves Alice's change -> Allowed
            PlatformConfigurationChangeDto approvedDto = configGovernanceService.approveConfiguration(
                    "CFG-TEST-PEER", approveReq, "bob.superadmin@hyrrapp.com");

            assertThat(approvedDto.getStatus()).isEqualTo(ConfigurationChangeStatus.APPROVED);
            assertThat(approvedDto.getApprovedBy()).isEqualTo("bob.superadmin@hyrrapp.com");
        }

        @Test
        @DisplayName("Should reject publishing unapproved changes with IllegalStateException")
        void testPublishUnapprovedChangeFails() {
            PlatformConfigurationChangeEntity draft = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-UNAPPROVED")
                    .configKey("hyrrapp.recommendation.threshold")
                    .category(ConfigurationCategory.RECOMMENDATION)
                    .proposedValue("0.85")
                    .status(ConfigurationChangeStatus.DRAFT) // not yet APPROVED
                    .requestedBy("alice@hyrrapp.com")
                    .justification("Initial proposal")
                    .build();

            when(configRepo.findByChangeRef("CFG-UNAPPROVED")).thenReturn(Optional.of(draft));

            assertThatThrownBy(() -> configGovernanceService.publishConfiguration("CFG-UNAPPROVED", "publisher@hyrrapp.com"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Only APPROVED configurations can be published");
        }

        @Test
        @DisplayName("Should publish approved change and update status to PUBLISHED")
        void testPublishApprovedConfiguration() {
            PlatformConfigurationChangeEntity approved = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-APPROVED")
                    .configKey("hyrrapp.recommendation.threshold")
                    .category(ConfigurationCategory.RECOMMENDATION)
                    .proposedValue("0.85")
                    .version(2)
                    .status(ConfigurationChangeStatus.APPROVED)
                    .requestedBy("alice@hyrrapp.com")
                    .approvedBy("bob@hyrrapp.com")
                    .justification("Approved threshold")
                    .createdAt(LocalDateTime.now())
                    .build();

            when(configRepo.findByChangeRef("CFG-APPROVED")).thenReturn(Optional.of(approved));
            when(configRepo.save(any(PlatformConfigurationChangeEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            PlatformConfigurationChangeDto publishedDto = configGovernanceService.publishConfiguration(
                    "CFG-APPROVED", "publisher@hyrrapp.com");

            assertThat(publishedDto.getStatus()).isEqualTo(ConfigurationChangeStatus.PUBLISHED);
            assertThat(publishedDto.getPublishedAt()).isNotNull();
        }

        @Test
        @DisplayName("Should request rollback approval without publishing or self-approving")
        void testRollbackConfiguration() {
            PlatformConfigurationChangeEntity v1 = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-V1")
                    .configKey("hyrrapp.ratelimit.requests-per-minute")
                    .category(ConfigurationCategory.RATE_LIMITING)
                    .proposedValue("1000")
                    .version(1)
                    .status(ConfigurationChangeStatus.PUBLISHED)
                    .requestedBy("system")
                    .justification("Initial")
                    .build();

            PlatformConfigurationChangeEntity v2 = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-V2-PUBLISHED")
                    .configKey("hyrrapp.ratelimit.requests-per-minute")
                    .category(ConfigurationCategory.RATE_LIMITING)
                    .currentValue("1000")
                    .proposedValue("5000")
                    .version(2)
                    .status(ConfigurationChangeStatus.PUBLISHED)
                    .requestedBy("alice@hyrrapp.com")
                    .justification("Increased rate limit")
                    .build();

            when(configRepo.findByChangeRef("CFG-V2-PUBLISHED")).thenReturn(Optional.of(v2));
            when(configRepo.findByConfigKeyOrderByVersionDesc("hyrrapp.ratelimit.requests-per-minute"))
                    .thenReturn(List.of(v2, v1));
            when(configRepo.save(any(PlatformConfigurationChangeEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            RollbackConfigurationRequest rollbackReq = RollbackConfigurationRequest.builder()
                    .targetVersion(1)
                    .justification("V2 rate limit too high; downstream redis saturation observed.")
                    .build();

            PlatformConfigurationChangeDto rolledBackDto = configGovernanceService.rollbackConfiguration(
                    "CFG-V2-PUBLISHED", rollbackReq, "sre.lead@hyrrapp.com");

            assertThat(rolledBackDto).isNotNull();
            assertThat(rolledBackDto.getVersion()).isEqualTo(3); // New version created
            assertThat(rolledBackDto.getStatus()).isEqualTo(ConfigurationChangeStatus.PENDING_APPROVAL);
            assertThat(rolledBackDto.getApprovedBy()).isNull();
            assertThat(rolledBackDto.getPublishedAt()).isNull();
            assertThat(v2.getStatus()).isEqualTo(ConfigurationChangeStatus.PUBLISHED);
            assertThat(rolledBackDto.getProposedValue()).isEqualTo("1000"); // Reverted to previous value
            assertThat(rolledBackDto.getJustification()).contains("ROLLBACK to v1");
        }

        @Test
        @DisplayName("Should reject rollback from a draft or to an unpublished version")
        void testRollbackRequiresPublishedVersions() {
            PlatformConfigurationChangeEntity draft = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-DRAFT")
                    .configKey("hyrrapp.ratelimit.requests-per-minute")
                    .status(ConfigurationChangeStatus.DRAFT)
                    .version(2)
                    .build();
            PlatformConfigurationChangeEntity published = PlatformConfigurationChangeEntity.builder()
                    .changeRef("CFG-PUBLISHED")
                    .configKey(draft.getConfigKey())
                    .status(ConfigurationChangeStatus.PUBLISHED)
                    .version(3)
                    .build();
            RollbackConfigurationRequest request = RollbackConfigurationRequest.builder()
                    .targetVersion(2)
                    .justification("Restore previous value")
                    .build();

            when(configRepo.findByChangeRef("CFG-DRAFT")).thenReturn(Optional.of(draft));
            assertThatThrownBy(() -> configGovernanceService.rollbackConfiguration("CFG-DRAFT", request, "admin"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Only PUBLISHED");

            when(configRepo.findByChangeRef("CFG-PUBLISHED")).thenReturn(Optional.of(published));
            when(configRepo.findByConfigKeyOrderByVersionDesc(published.getConfigKey()))
                    .thenReturn(List.of(published, draft));
            assertThatThrownBy(() -> configGovernanceService.rollbackConfiguration("CFG-PUBLISHED", request, "admin"))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("previously published");
            verify(configRepo, never()).save(any(PlatformConfigurationChangeEntity.class));
        }
    }

    @Nested
    @DisplayName("3. Emergency Operations & Kill Switch Governance")
    class EmergencyOperationsTests {

        @Test
        @DisplayName("Should execute global workflow kill switch toggle with audit trail")
        void testToggleWorkflowKillSwitch() {
            when(workflowEmergencyControlService.updateEmergencyControl(any(), any()))
                    .thenReturn(EmergencyControlStatusDto.builder()
                            .globalKillSwitchActive(true)
                            .build());

            EmergencyControlToggleRequest req = EmergencyControlToggleRequest.builder()
                    .controlType("WORKFLOW_KILL_SWITCH")
                    .active(true)
                    .reason("Emergency containment of runaway email automation rule.")
                    .build();

            boolean result = operationsService.toggleEmergencyControl(req, "superadmin@hyrrapp.com", "127.0.0.1");

            assertThat(result).isTrue();
            verify(workflowEmergencyControlService, times(1)).updateEmergencyControl(any(), any());
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should execute platform maintenance mode toggle with audit trail")
        void testToggleMaintenanceMode() {
            EmergencyControlToggleRequest req = EmergencyControlToggleRequest.builder()
                    .controlType("MAINTENANCE_MODE")
                    .active(true)
                    .reason("Emergency database schema patch application.")
                    .build();

            boolean result = operationsService.toggleEmergencyControl(req, "superadmin@hyrrapp.com", "127.0.0.1");

            assertThat(result).isTrue();
            verify(platformGovernanceService, times(1)).toggleMaintenance(any(), any());
            verify(auditLogService, atLeastOnce()).logAction(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should reject emergency toggle without mandatory justification")
        void testEmergencyToggleRequiresJustification() {
            EmergencyControlToggleRequest req = EmergencyControlToggleRequest.builder()
                    .controlType("WORKFLOW_KILL_SWITCH")
                    .active(true)
                    .reason("   ") // blank reason
                    .build();

            assertThatThrownBy(() -> operationsService.toggleEmergencyControl(req, "superadmin@hyrrapp.com", "127.0.0.1"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Reason is mandatory for emergency controls");
        }
    }

    @Nested
    @DisplayName("4. Operations Summary & Privileged Access RBAC")
    class OperationsSummaryTests {

        @Test
        @DisplayName("Should aggregate comprehensive operations summary across incidents, configs, and health")
        void testGetOperationsSummary() {
            when(healthIndicator.health()).thenReturn(Health.status(Status.UP).build());
            when(incidentRepo.count()).thenReturn(15L);
            when(incidentService.countOpenIncidents()).thenReturn(3L);
            when(incidentService.countCriticalIncidents()).thenReturn(1L);
            when(configRepo.countByStatus(ConfigurationChangeStatus.PENDING_APPROVAL)).thenReturn(2L);
            when(configRepo.countByStatus(ConfigurationChangeStatus.DRAFT)).thenReturn(1L);
            when(platformGovernanceService.isMaintenanceActive()).thenReturn(false);
            when(workflowEmergencyControlService.isGlobalKillSwitchActive()).thenReturn(false);

            OperationsSummaryDto summary = operationsService.getOperationsSummary();

            assertThat(summary).isNotNull();
            assertThat(summary.getSystemStatus()).isEqualTo("DEGRADED"); // criticalIncidents > 0 downgrades to DEGRADED
            assertThat(summary.getTotalIncidentsCount()).isEqualTo(15L);
            assertThat(summary.getOpenIncidentsCount()).isEqualTo(3L);
            assertThat(summary.getCriticalIncidentsCount()).isEqualTo(1L);
            assertThat(summary.getPendingConfigurationApprovals()).isEqualTo(2L);
            assertThat(summary.isMaintenanceModeActive()).isFalse();
            assertThat(summary.isGlobalKillSwitchActive()).isFalse();
        }

        @Test
        @DisplayName("Should return privileged access role breakdown with least-privilege standards")
        void testGetPrivilegedAccessSummary() {
            List<PrivilegedAccessSummaryDto> privileged = operationsService.getPrivilegedAccessOverview();

            assertThat(privileged).isNotNull();
            assertThat(privileged).hasSize(4);
            assertThat(privileged)
                    .extracting(PrivilegedAccessSummaryDto::getRole)
                    .containsExactlyInAnyOrder("ROLE_SUPER_ADMIN", "ROLE_ADMIN", "ROLE_COMPANY_OWNER", "ROLE_COMPANY_ADMIN");
        }
    }

    @Nested
    @DisplayName("5. Super Admin Operations REST Controller API Verification")
    class ControllerApiTests {

        @Test
        @DisplayName("GET /api/v1/admin/operations/summary should return HTTP 200 with operations summary")
        void testGetSummaryEndpoint() {
            when(healthIndicator.health()).thenReturn(Health.status(Status.UP).build());
            when(incidentRepo.count()).thenReturn(5L);

            ResponseEntity<ApiResponse<OperationsSummaryDto>> response = operationsController.getOperationsSummary();

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().isSuccess()).isTrue();
            assertThat(response.getBody().getData().getSystemStatus()).isEqualTo("UP");
        }

        @Test
        @DisplayName("POST /api/v1/admin/operations/incidents should declare incident and return HTTP 200")
        void testCreateIncidentEndpoint() {
            CreateIncidentRequest req = CreateIncidentRequest.builder()
                    .title("API Latency Spike")
                    .description("Gateway timeout on search")
                    .severity(IncidentSeverity.SEV_2_HIGH)
                    .category(IncidentCategory.LATENCY)
                    .build();

            when(incidentRepo.save(any(AdminIncidentEntity.class))).thenAnswer(inv -> inv.getArgument(0));

            ResponseEntity<ApiResponse<AdminIncidentDto>> response = operationsController.createIncident(
                    req, null, "corr-ctrl-1", "trace-ctrl-1");

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData().getTitle()).isEqualTo("API Latency Spike");
        }

        @Test
        @DisplayName("POST /api/v1/admin/operations/emergency-controls/toggle should trigger emergency control toggle")
        void testEmergencyControlsEndpoint() {
            EmergencyControlToggleRequest req = EmergencyControlToggleRequest.builder()
                    .controlType("MAINTENANCE_MODE")
                    .active(false)
                    .reason("Platform maintenance window complete.")
                    .build();

            when(platformGovernanceService.toggleMaintenance(any(), any())).thenReturn(null);

            ResponseEntity<ApiResponse<Boolean>> response = operationsController.toggleEmergencyControl(
                    req, null, null);

            assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
            assertThat(response.getBody()).isNotNull();
            assertThat(response.getBody().getData()).isTrue();
        }
    }
}
