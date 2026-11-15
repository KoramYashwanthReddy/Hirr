package com.hyrrapp.modules.support.sla;

import com.hyrrapp.modules.support.sla.dto.*;
import com.hyrrapp.modules.support.sla.service.impl.SlaPolicyServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class SlaPolicyServiceTest {

    private SlaPolicyServiceImpl slaPolicyService;

    @BeforeEach
    void setUp() {
        slaPolicyService = new SlaPolicyServiceImpl();
        slaPolicyService.init();
    }

    @Test
    @DisplayName("Should load seeded SLA policies from catalog on initialization")
    void testCatalogInitialization() {
        List<SlaPolicyDto> policies = slaPolicyService.listPolicies(null, null, null, 0, 50);
        assertNotNull(policies);
        assertTrue(policies.size() >= 4);

        Optional<SlaPolicyDto> defaultGlobal = policies.stream()
                .filter(SlaPolicyDto::isDefault)
                .findFirst();
        assertTrue(defaultGlobal.isPresent());
        assertEquals("Standard Global Baseline SLA", defaultGlobal.get().getName());
        assertEquals(SlaPolicyStatus.ACTIVE, defaultGlobal.get().getStatus());
        assertEquals(2, defaultGlobal.get().getCommitments().size());
    }

    @Test
    @DisplayName("Should create draft policy and validate commitments and scope")
    void testCreateDraftPolicyAndValidation() {
        CreateSlaPolicyRequest req = CreateSlaPolicyRequest.builder()
                .name("High Urgency Escaped Defect SLA")
                .description("Targeted SLA for high urgency defects")
                .scope(SlaPolicyScope.GLOBAL)
                .matchingConditions(SlaMatchingConditionsDto.builder()
                        .priorities(List.of("HIGH"))
                        .severities(List.of("SEV-2"))
                        .build())
                .commitments(List.of(
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 30, true),
                        new SlaCommitmentDto(SlaCommitmentType.RESOLUTION, 360, true)
                ))
                .build();

        SlaPolicyDto created = slaPolicyService.createPolicy(req, "ADMIN_OPERATOR");
        assertNotNull(created);
        assertEquals(SlaPolicyStatus.DRAFT, created.getStatus());
        assertEquals(1, created.getVersion());

        SlaPolicyValidationResultDto validation = slaPolicyService.validatePolicy(created.getId());
        assertTrue(validation.isValid());
        assertTrue(validation.getErrors().isEmpty());
    }

    @Test
    @DisplayName("Should enforce valid lifecycle transitions and activate policy")
    void testPolicyLifecycleTransitions() {
        CreateSlaPolicyRequest req = CreateSlaPolicyRequest.builder()
                .name("Lifecycle Transition Test Policy")
                .scope(SlaPolicyScope.GLOBAL)
                .commitments(List.of(
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 45, true)
                ))
                .build();

        SlaPolicyDto created = slaPolicyService.createPolicy(req, "ADMIN_1");
        assertEquals(SlaPolicyStatus.DRAFT, created.getStatus());

        // DRAFT -> ACTIVE
        SlaPolicyDto activated = slaPolicyService.activatePolicy(created.getId(), "ADMIN_1");
        assertEquals(SlaPolicyStatus.ACTIVE, activated.getStatus());
        assertNotNull(activated.getActivatedAt());

        // ACTIVE -> INACTIVE
        SlaPolicyDto deactivated = slaPolicyService.deactivatePolicy(created.getId(), "ADMIN_1");
        assertEquals(SlaPolicyStatus.INACTIVE, deactivated.getStatus());
        assertNotNull(deactivated.getDeactivatedAt());

        // INACTIVE -> ACTIVE
        SlaPolicyDto reactivated = slaPolicyService.activatePolicy(created.getId(), "ADMIN_1");
        assertEquals(SlaPolicyStatus.ACTIVE, reactivated.getStatus());
    }

    @Test
    @DisplayName("Should resolve policy with high-specificity critical technical match")
    void testDeterministicResolutionSpecificMatch() {
        SlaPolicyResolutionRequest req = SlaPolicyResolutionRequest.builder()
                .ticketReference("HIRR-TECH-901")
                .priority("CRITICAL")
                .severity("SEV-1")
                .categoryCode("TECH_ISSUE")
                .channel("IN_APP")
                .companyId("comp-generic")
                .build();

        SlaPolicyResolutionResultDto result = slaPolicyService.resolvePolicy(req);
        assertEquals(SlaResolutionOutcome.MATCHED, result.getOutcome());
        assertNotNull(result.getMatchedPolicy());
        assertEquals("SLA-POL-CRIT-TECH", result.getMatchedPolicy().getId());
        assertEquals(15, result.getMatchedPolicy().getCommitments().stream()
                .filter(c -> c.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().get().getTargetMinutes());
        assertTrue(result.getResolutionRationale().contains("Critical Technical Incident SLA"));
    }

    @Test
    @DisplayName("Should resolve policy for billing category match")
    void testDeterministicResolutionCategoryMatch() {
        SlaPolicyResolutionRequest req = SlaPolicyResolutionRequest.builder()
                .ticketReference("HIRR-BIL-401")
                .priority("MEDIUM")
                .categoryCode("BILLING")
                .channel("EMAIL")
                .build();

        SlaPolicyResolutionResultDto result = slaPolicyService.resolvePolicy(req);
        assertEquals(SlaResolutionOutcome.MATCHED, result.getOutcome());
        assertEquals("SLA-POL-BILLING-FAST", result.getMatchedPolicy().getId());
        assertEquals(60, result.getMatchedPolicy().getCommitments().stream()
                .filter(c -> c.getCommitmentType() == SlaCommitmentType.FIRST_RESPONSE)
                .findFirst().get().getTargetMinutes());
    }

    @Test
    @DisplayName("Should prioritize Tenant-specific VIP policy over global policies")
    void testDeterministicResolutionTenantVIP() {
        SlaPolicyResolutionRequest req = SlaPolicyResolutionRequest.builder()
                .ticketReference("HIRR-ACME-001")
                .companyId("comp-101")
                .priority("LOW")
                .categoryCode("GENERAL")
                .channel("LIVE_CHAT")
                .build();

        SlaPolicyResolutionResultDto result = slaPolicyService.resolvePolicy(req);
        assertEquals(SlaResolutionOutcome.MATCHED, result.getOutcome());
        assertEquals("SLA-POL-TENANT-VIP", result.getMatchedPolicy().getId());
        assertEquals(SlaPolicyScope.TENANT, result.getMatchedPolicy().getScope());
        assertEquals("comp-101", result.getMatchedPolicy().getTenantId());
    }

    @Test
    @DisplayName("Should fall back to global default baseline when no specific policy matches")
    void testDeterministicResolutionGlobalDefault() {
        SlaPolicyResolutionRequest req = SlaPolicyResolutionRequest.builder()
                .ticketReference("HIRR-GEN-101")
                .priority("LOW")
                .categoryCode("GENERAL_INQUIRY")
                .channel("EMAIL")
                .companyId("unregistered-org")
                .build();

        SlaPolicyResolutionResultDto result = slaPolicyService.resolvePolicy(req);
        assertEquals(SlaResolutionOutcome.DEFAULT_APPLIED, result.getOutcome());
        assertEquals("SLA-POL-GLOBAL-DEF", result.getMatchedPolicy().getId());
        assertTrue(result.getMatchedPolicy().isDefault());
    }

    @Test
    @DisplayName("Should detect ambiguous matching policies with identical specificity")
    void testAmbiguousPolicyConflictDetection() {
        // Create two conflicting active policies with identical matching conditions
        CreateSlaPolicyRequest p1 = CreateSlaPolicyRequest.builder()
                .name("Conflict Policy Alpha")
                .scope(SlaPolicyScope.GLOBAL)
                .matchingConditions(SlaMatchingConditionsDto.builder()
                        .categoryCodes(List.of("SECURITY_AUDIT"))
                        .build())
                .commitments(List.of(new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 20, false)))
                .build();
        SlaPolicyDto created1 = slaPolicyService.createPolicy(p1, "ADMIN");
        slaPolicyService.activatePolicy(created1.getId(), "ADMIN");

        CreateSlaPolicyRequest p2 = CreateSlaPolicyRequest.builder()
                .name("Conflict Policy Beta")
                .scope(SlaPolicyScope.GLOBAL)
                .matchingConditions(SlaMatchingConditionsDto.builder()
                        .categoryCodes(List.of("SECURITY_AUDIT"))
                        .build())
                .commitments(List.of(new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 25, false)))
                .build();
        SlaPolicyDto created2 = slaPolicyService.createPolicy(p2, "ADMIN");
        slaPolicyService.activatePolicy(created2.getId(), "ADMIN");

        SlaPolicyResolutionRequest req = SlaPolicyResolutionRequest.builder()
                .categoryCode("SECURITY_AUDIT")
                .build();

        SlaPolicyResolutionResultDto result = slaPolicyService.resolvePolicy(req);
        assertEquals(SlaResolutionOutcome.AMBIGUOUS_MATCH, result.getOutcome());
        assertNull(result.getMatchedPolicy(), "Ambiguous resolution must not arbitrarily select a policy");
        assertTrue(result.getResolutionRationale().contains("Conflict Policy Alpha"));
        assertTrue(result.getResolutionRationale().contains("Conflict Policy Beta"));
    }

    @Test
    @DisplayName("Should increment policy version and preserve audit version snapshots on update")
    void testPolicyVersioningOnUpdate() {
        SlaPolicyDto policy = slaPolicyService.getPolicyById("SLA-POL-CRIT-TECH").orElseThrow();
        assertEquals(1, policy.getVersion());

        UpdateSlaPolicyRequest updateReq = UpdateSlaPolicyRequest.builder()
                .name("Critical Technical Incident SLA v2")
                .description("Updated resolution targets")
                .changeReason("Shortened resolution target from 120m to 90m")
                .commitments(List.of(
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 15, false),
                        new SlaCommitmentDto(SlaCommitmentType.RESOLUTION, 90, false)
                ))
                .build();

        SlaPolicyDto updated = slaPolicyService.updatePolicy(policy.getId(), updateReq, "LEAD_ADMIN");
        assertEquals(2, updated.getVersion());
        assertEquals("Critical Technical Incident SLA v2", updated.getName());

        List<SlaPolicyVersionDto> versions = slaPolicyService.getPolicyVersions(policy.getId());
        assertTrue(versions.size() >= 2);
        assertEquals(2, versions.get(0).getVersionNumber());
        assertTrue(versions.get(0).getChangeReason().contains("Shortened resolution target"));
    }

    @Test
    @DisplayName("Should assign SLA to ticket and retrieve ticket SLA assignment")
    void testTicketSlaAssignmentPersistence() {
        SlaPolicyResolutionRequest context = SlaPolicyResolutionRequest.builder()
                .ticketReference("HIRR-TEST-5501")
                .priority("CRITICAL")
                .severity("SEV-1")
                .categoryCode("TECH_ISSUE")
                .build();

        TicketSlaAssignmentDto assignment = slaPolicyService.assignSlaToTicket("HIRR-TEST-5501", context);
        assertNotNull(assignment);
        assertEquals("HIRR-TEST-5501", assignment.getTicketReference());
        assertEquals("SLA-POL-CRIT-TECH", assignment.getPolicyId());
        assertEquals(SlaResolutionOutcome.MATCHED, assignment.getOutcome());

        Optional<TicketSlaAssignmentDto> retrieved = slaPolicyService.getTicketSlaAssignment("HIRR-TEST-5501");
        assertTrue(retrieved.isPresent());
        assertEquals("SLA-POL-CRIT-TECH", retrieved.get().getPolicyId());
    }

    @Test
    @DisplayName("Should reject invalid commitments with negative or excessive durations")
    void testInvalidDurationsRejected() {
        SlaCommitmentDto zeroMinutes = new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 0, true);
        assertThrows(IllegalArgumentException.class, zeroMinutes::validate);

        SlaCommitmentDto negativeMinutes = new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, -10, true);
        assertThrows(IllegalArgumentException.class, negativeMinutes::validate);

        SlaCommitmentDto excessiveMinutes = new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 50000, true);
        assertThrows(IllegalArgumentException.class, excessiveMinutes::validate);
    }

    @Test
    @DisplayName("Should reject policies with duplicate commitment types")
    void testDuplicateCommitmentTypeRejected() {
        CreateSlaPolicyRequest req = CreateSlaPolicyRequest.builder()
                .name("Duplicate Commitment Policy")
                .scope(SlaPolicyScope.GLOBAL)
                .commitments(List.of(
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 30, true),
                        new SlaCommitmentDto(SlaCommitmentType.FIRST_RESPONSE, 60, true) // duplicate FIRST_RESPONSE
                ))
                .build();

        assertThrows(InvalidSlaPolicyException.class, () -> slaPolicyService.createPolicy(req, "ADMIN"));
    }
}

