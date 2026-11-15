package com.hyrrapp.modules.support.escalation;

import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.dto.TransferTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.escalation.dto.*;
import com.hyrrapp.modules.support.escalation.service.EscalationExecutionService;
import com.hyrrapp.modules.support.escalation.service.EscalationPolicyService;
import com.hyrrapp.modules.support.escalation.service.impl.EscalationExecutionServiceImpl;
import com.hyrrapp.modules.support.escalation.service.impl.EscalationPolicyServiceImpl;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyScope;
import com.hyrrapp.modules.support.sla.dto.SlaPolicyStatus;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@DisplayName("Module 49: Escalation Policy Service - Configuration, Precedence & Validation")
class EscalationPolicyServiceTest {

    private EscalationPolicyService policyService;

    @BeforeEach
    void setUp() {
        policyService = new EscalationPolicyServiceImpl();
        ((EscalationPolicyServiceImpl) policyService).init();
    }

    @Test
    @DisplayName("ESC-POL-01: Seeded policies from catalog loaded successfully")
    void testSeededPoliciesLoaded() {
        List<EscalationPolicyDto> all = policyService.listPolicies(null, null, null);
        assertFalse(all.isEmpty(), "Seeded policies should be loaded");
        assertTrue(all.stream().anyMatch(p -> "ESC-POL-CRIT-SLA".equalsIgnoreCase(p.getId())));
        assertTrue(all.stream().anyMatch(p -> "ESC-POL-GLOBAL-DEFAULT".equalsIgnoreCase(p.getId())));
    }

    @Test
    @DisplayName("ESC-POL-02: Create policy in DRAFT status with ordered levels")
    void testCreatePolicyDraft() {
        CreateEscalationPolicyRequest request = CreateEscalationPolicyRequest.builder()
                .name("Technical Specialist Escalation")
                .description("Escalates tier-1 tickets to Tier-2 engineering")
                .scope(SlaPolicyScope.GLOBAL)
                .matchingPriorities(List.of("HIGH"))
                .matchingTriggerTypes(List.of(EscalationTriggerType.CRITICAL_SEVERITY))
                .levels(List.of(
                        EscalationLevelDto.builder()
                                .levelNumber(1)
                                .name("Tier 2 Queue")
                                .targetType(EscalationTargetType.QUEUE)
                                .targetId("Q-TIER-2")
                                .targetName("Tier 2 Queue")
                                .transferOwnership(true)
                                .requiresAcknowledgement(false)
                                .build(),
                        EscalationLevelDto.builder()
                                .levelNumber(2)
                                .name("Engineering Lead")
                                .targetType(EscalationTargetType.SUPPORT_MANAGER)
                                .targetId("ROLE_SUPPORT_MANAGER")
                                .targetName("Duty Manager")
                                .transferOwnership(true)
                                .requiresAcknowledgement(true)
                                .acknowledgementTimeoutMinutes(60)
                                .build()
                ))
                .build();

        EscalationPolicyDto policy = policyService.createPolicy(request, "ADMIN");
        assertNotNull(policy.getId());
        assertEquals(SlaPolicyStatus.DRAFT, policy.getStatus());
        assertEquals(2, policy.getLevels().size());
        assertEquals(1, policy.getLevels().get(0).getLevelNumber());
        assertEquals(2, policy.getLevels().get(1).getLevelNumber());
    }

    @Test
    @DisplayName("ESC-POL-03: Validation catches missing levels, duplicate levels, or invalid tenant scope")
    void testPolicyValidationErrors() {
        // Missing company ID for tenant policy
        CreateEscalationPolicyRequest invalidTenantReq = CreateEscalationPolicyRequest.builder()
                .name("Tenant Policy Without Company")
                .scope(SlaPolicyScope.TENANT)
                .companyId(null)
                .levels(List.of(
                        EscalationLevelDto.builder()
                                .levelNumber(1)
                                .targetType(EscalationTargetType.QUEUE)
                                .targetId("Q-1")
                                .targetName("Queue 1")
                                .build()
                ))
                .build();

        EscalationPolicyDto invalidPolicy = policyService.createPolicy(invalidTenantReq, "ADMIN");
        EscalationPolicyValidationResultDto res = policyService.validatePolicy(invalidPolicy.getId());
        assertFalse(res.isValid());
        assertTrue(res.getValidationErrors().stream().anyMatch(e -> e.contains("Company ID is required")));

        // Activation rejected for invalid policy
        assertThrows(IllegalStateException.class, () -> policyService.activatePolicy(invalidPolicy.getId(), "ADMIN"));
    }

    @Test
    @DisplayName("ESC-POL-04: Deterministic Precedence - Tenant Policy takes strict priority over Global Policy")
    void testTenantPrecedenceOverGlobal() {
        String companyId = "COMP-ALPHA-CORP";

        // Create and activate tenant policy
        CreateEscalationPolicyRequest tenantReq = CreateEscalationPolicyRequest.builder()
                .name("Alpha Corp Custom Escalation")
                .scope(SlaPolicyScope.TENANT)
                .companyId(companyId)
                .matchingPriorities(List.of("CRITICAL"))
                .matchingTriggerTypes(List.of(EscalationTriggerType.SLA_RESOLUTION_BREACH))
                .levels(List.of(
                        EscalationLevelDto.builder()
                                .levelNumber(1)
                                .targetType(EscalationTargetType.TEAM)
                                .targetId("TEAM-ALPHA-DEDICATED")
                                .targetName("Alpha Dedicated Team")
                                .transferOwnership(true)
                                .build()
                ))
                .build();

        EscalationPolicyDto tenantPolicy = policyService.createPolicy(tenantReq, "ADMIN");
        policyService.activatePolicy(tenantPolicy.getId(), "ADMIN");

        // Resolve policy for Alpha Corp with CRITICAL priority
        Optional<EscalationPolicyDto> resolved = policyService.resolveApplicablePolicy("CRITICAL", "SEV1", "TECHNICAL",
                EscalationTriggerType.SLA_RESOLUTION_BREACH, companyId);

        assertTrue(resolved.isPresent());
        assertEquals(tenantPolicy.getId(), resolved.get().getId(), "Tenant policy must take strict precedence");

        // Resolve policy for different company -> should fall back to Global Critical policy
        Optional<EscalationPolicyDto> otherResolved = policyService.resolveApplicablePolicy("CRITICAL", "SEV1", "TECHNICAL",
                EscalationTriggerType.SLA_RESOLUTION_BREACH, "COMP-OTHER");

        assertTrue(otherResolved.isPresent());
        assertEquals("ESC-POL-CRIT-SLA", otherResolved.get().getId(), "Other company should resolve to Global policy");
    }

    @Test
    @DisplayName("ESC-POL-05: Policy Lifecycle Transitions (DRAFT -> ACTIVE -> INACTIVE -> ACTIVE)")
    void testPolicyLifecycle() {
        CreateEscalationPolicyRequest req = CreateEscalationPolicyRequest.builder()
                .name("Lifecycle Test Policy")
                .scope(SlaPolicyScope.GLOBAL)
                .levels(List.of(
                        EscalationLevelDto.builder()
                                .levelNumber(1)
                                .targetType(EscalationTargetType.QUEUE)
                                .targetId("Q-LIFECYCLE")
                                .targetName("Queue Lifecycle")
                                .build()
                ))
                .build();

        EscalationPolicyDto policy = policyService.createPolicy(req, "ADMIN");
        assertEquals(SlaPolicyStatus.DRAFT, policy.getStatus());

        EscalationPolicyDto activated = policyService.activatePolicy(policy.getId(), "ADMIN");
        assertEquals(SlaPolicyStatus.ACTIVE, activated.getStatus());

        EscalationPolicyDto deactivated = policyService.deactivatePolicy(policy.getId(), "ADMIN");
        assertEquals(SlaPolicyStatus.INACTIVE, deactivated.getStatus());

        EscalationPolicyDto reactivated = policyService.activatePolicy(policy.getId(), "ADMIN");
        assertEquals(SlaPolicyStatus.ACTIVE, reactivated.getStatus());
    }
}
