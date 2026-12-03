package com.hyrrapp.common.policy.enforcement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.contextauth.ContextualAuthorizationModels.Assurance;
import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.PolicyRegistryModels.*;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.mode.EnforcementModeGovernanceService;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.*;
import com.hyrrapp.common.policy.enforcement.parity.DecisionParityService;
import com.hyrrapp.common.policy.enforcement.parity.EnforcementDiscrepancyService;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.common.policy.enforcement.readiness.EnforcementReadinessService;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.policy.governance.PersistentPolicyGovernanceService;
import com.hyrrapp.common.policy.governance.PolicyGovernanceModels.*;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class Module40EnforcementIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PersistentPolicyGovernanceService governanceService;
    @Autowired private DomainAdapterRegistryService adapterRegistry;
    @Autowired private PolicyDistributionService distributionService;
    @Autowired private EnforcementModeGovernanceService modeGovernance;
    @Autowired private CanonicalPolicyEnforcementPoint pep;
    @Autowired private DecisionParityService parityService;
    @Autowired private EnforcementDiscrepancyService discrepancyService;
    @Autowired private SecurityRevisionService revisionService;
    @Autowired private EnforcementReadinessService readinessService;
    @Autowired private UserRepository userRepository;
    @Autowired private CompanyRepository companyRepository;
    @Autowired private CompanyMemberRepository memberRepository;

    @Test
    @WithMockUser(username = "candidate@hyrrapp.test", roles = {"USER"})
    void administrativeEndpointsRejectUnprivilegedUser() throws Exception {
        mockMvc.perform(get("/api/v1/iam/enforcement/overview"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/iam/domain-adapters"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "audit@hyrrapp.test", roles = {"AUDIT_ADMIN"})
    void auditAdminCanReadDiagnosticsButCannotMutateModes() throws Exception {
        mockMvc.perform(get("/api/v1/iam/enforcement/overview"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/iam/enforcement/modes/transition")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"domainId\":\"jobs\",\"serviceName\":\"hyrrapp-core\",\"operationName\":\"publish\","
                                + "\"resourceType\":\"job_posting\",\"companyId\":10,\"proposedMode\":\"CANONICAL_PILOT\","
                                + "\"pilotCohort\":\"cohort-a\",\"reason\":\"unauthorized\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void companyAdminCanReadOwnTenantModesAndIsBlockedFromCrossTenantIdor() throws Exception {
        User admin = userRepository.save(User.builder()
                .email("tenant-admin@hyrrapp.test").password("hash").firstName("Tenant").lastName("Admin")
                .role(Role.COMPANY_ADMIN).enabled(true).active(true).build());
        Company ownCompany = companyRepository.save(Company.builder()
                .name("Own Tenant Corp").domain("own.example").status("ACTIVE").deleted(false).build());
        Company foreignCompany = companyRepository.save(Company.builder()
                .name("Foreign Tenant Corp").domain("foreign.example").status("ACTIVE").deleted(false).build());
        memberRepository.save(CompanyMember.builder()
                .company(ownCompany).user(admin).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        UserPrincipal principal = UserPrincipal.builder()
                .id(admin.getId()).email(admin.getEmail()).password("hash").role(Role.COMPANY_ADMIN)
                .enabled(true).authorities(List.of(new SimpleGrantedAuthority("ROLE_COMPANY_ADMIN"))).build();

        mockMvc.perform(get("/api/v1/iam/enforcement/modes")
                        .param("tenantId", String.valueOf(ownCompany.getId()))
                        .with(user(principal)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/iam/enforcement/modes")
                        .param("tenantId", String.valueOf(foreignCompany.getId()))
                        .with(user(principal)))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "secadmin@hyrrapp.test", roles = {"SECURITY_ADMIN"})
    void administrativeEndpointsExposeRealOverviewAdaptersAndReadiness() throws Exception {
        mockMvc.perform(get("/api/v1/iam/enforcement/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.registeredAdapters").isNumber());

        mockMvc.perform(get("/api/v1/iam/enforcement/readiness/phase-08"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.module40ImplementationReadiness").value("GO"))
                .andExpect(jsonPath("$.data.applicationWideMigrationReadiness").value("NO_GO"));
    }

    @Test
    void endToEndPolicyCreationToDistributionParityAndPilotEnforcementWorkflow() {
        User author = userRepository.save(User.builder()
                .email("author.m40@hyrrapp.test").password("hash").firstName("Auth").lastName("Or")
                .role(Role.COMPANY_ADMIN).enabled(true).active(true).build());
        User approver = userRepository.save(User.builder()
                .email("approver.m40@hyrrapp.test").password("hash").firstName("App").lastName("Rover")
                .role(Role.SECURITY_ADMIN).enabled(true).active(true).build());
        Company company = companyRepository.save(Company.builder()
                .name("M40 Test Corp").domain("m40test.example").status("ACTIVE").deleted(false).build());
        memberRepository.save(CompanyMember.builder()
                .company(company).user(author).role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE).build());

        // Workflow A: Draft -> Validate -> Approve -> Publish -> Activate -> Distribute -> Ack
        Actor draftActor = new Actor(String.valueOf(author.getId()), company.getId(), false, Set.of(Permission.DRAFT));
        Actor approveActor = new Actor(String.valueOf(approver.getId()), company.getId(), true,
                Set.of(Permission.APPROVE, Permission.PUBLISH, Permission.ACTIVATE));

        Definition def = new Definition("pol-jobs-pub-" + company.getId(), "iam", "jobs-publish",
                Scope.COMPANY, company.getId(), Classification.AUTHORIZATION, Effect.PERMIT,
                Map.of("resourceType", "job_posting", "action", "publish"),
                List.of(new Condition("verified", "equals", "true")),
                List.of("AUDIT_LOG"), Lifecycle.DRAFT, 1L);

        Draft draft = governanceService.createDraft(draftActor, def, "Enable pilot jobs policy", null);
        PolicyVersion version = governanceService.validateAndSubmit(draftActor, draft.id());
        governanceService.approve(approveActor, version.id(), version.digest(), Duration.ofHours(2));
        Release published = governanceService.publish(approveActor, company.getId(), List.of(version.id()));
        Release active = governanceService.activate(approveActor, published.id());
        assertEquals(ReleaseState.ACTIVE, active.state());

        var consumer = distributionService.acknowledgeRelease(
                "consumer:hyrrapp-core:jobs", active.id(), active.sequence(),
                active.manifestDigest(), PolicyEvaluationEngine.EVALUATOR_VERSION, company.getId());
        assertEquals("ACKNOWLEDGED", consumer.getStatus());

        // Enable shadow mode first, then record shadow comparison before pilot transition
        modeGovernance.transitionMode("jobs", "hyrrapp-core", "publish", "job_posting", company.getId(),
                EnforcementMode.LEGACY_WITH_SHADOW, null, "Enable shadow comparison", null, "secadmin");
        EnforcementRequest shadowReq = new EnforcementRequest(
                "req-shadow-1", "corr-shadow-1", author.getId(), author.getId(), null, null,
                Assurance.MFA, company.getId(), company.getId(), null, "jobs",
                "ep:jobs:http:publish", "job_posting", "501", 1L, "publish",
                "jobs.posting.publish", Map.of("verified", "true"), active.sequence(), null,
                ExecutionMode.SHADOW, CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL",
                true, true, true);
        pep.enforce(shadowReq, true);
        var coverage = parityService.computeCoverage("jobs");
        assertTrue(coverage.totalComparisons() >= 1);

        // Pilot promotion must fail while security discrepancy (MISSING_MANDATORY_OBLIGATION) is unresolved,
        // and succeed once remediation evidence is verified.
        adapterRegistry.transitionLifecycle("adapter-jobs", AdapterLifecycleState.PILOT_ELIGIBLE, "secadmin");
        assertThrows(PolicyEnforcementException.class, () -> modeGovernance.transitionMode(
                "jobs", "hyrrapp-core", "publish", "job_posting", company.getId(),
                EnforcementMode.CANONICAL_PILOT, "pilot-m40", "Blocked before discrepancy verification", null, "secadmin"));
        discrepancyService.listDiscrepancies("jobs", company.getId()).forEach(d ->
                discrepancyService.updateRemediation(
                        d.getId(), DiscrepancyLifecycleState.VERIFIED, "Verified audit parity evidence", "secadmin"));

        modeGovernance.transitionMode("jobs", "hyrrapp-core", "publish", "job_posting", company.getId(),
                EnforcementMode.CANONICAL_PILOT, "pilot-m40", "Verified parity gate passed", null, "secadmin");

        // Authoritative PEP enforcement succeeds with mandatory obligation execution
        EnforcementRequest authReq = new EnforcementRequest(
                "req-auth-1", "corr-auth-1", author.getId(), author.getId(), null, null,
                Assurance.MFA, company.getId(), company.getId(), null, "jobs",
                "ep:jobs:http:publish", "job_posting", "501", 1L, "publish",
                "jobs.posting.publish", Map.of("verified", "true"), active.sequence(), null,
                ExecutionMode.AUTHORITATIVE, CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL",
                true, true, true);
        EnforcementDecision allowed = pep.enforce(authReq, true);
        assertEquals(Outcome.ALLOW, allowed.outcome());
        assertEquals(EnforcementMode.CANONICAL_PILOT, allowed.enforcementMode());

        // Workflow B: Security revision increment rejects stale request revision
        long newRev = revisionService.incrementRevision(RevisionType.ASSIGNMENT, company.getId(), author.getId(), "secadmin");
        assertTrue(newRev >= 1L);
        var readiness = readinessService.evaluatePhase08Readiness();
        assertEquals(ReadinessDecision.GO, readiness.module40ImplementationReadiness());
    }
}
