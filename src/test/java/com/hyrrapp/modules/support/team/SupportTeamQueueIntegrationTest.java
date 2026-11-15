package com.hyrrapp.modules.support.team;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.authorization.security.SupportSecurityEvaluator;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.queue.dto.AddQueueMemberRequest;
import com.hyrrapp.modules.support.queue.dto.CreateSupportQueueRequest;
import com.hyrrapp.modules.support.queue.dto.QueueMembershipDto;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.impl.SupportQueueServiceImpl;
import com.hyrrapp.modules.support.team.dto.AddTeamMemberRequest;
import com.hyrrapp.modules.support.team.dto.CreateSupportTeamRequest;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.dto.SupportTeamMembershipDto;
import com.hyrrapp.modules.support.team.service.impl.SupportTeamServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@DisplayName("Module 52: Support Team, Department & Specialist Queue Integration Test Suite")
class SupportTeamQueueIntegrationTest {

    private SupportIdentityService supportIdentityService;
    private SupportTeamServiceImpl teamService;
    private SupportQueueServiceImpl queueService;

    @BeforeEach
    void setUp() {
        supportIdentityService = Mockito.mock(SupportIdentityService.class);
        when(supportIdentityService.getAssignments(any(), any(), any())).thenReturn(Collections.emptyList());

        teamService = new SupportTeamServiceImpl(supportIdentityService);
        teamService.init();

        queueService = new SupportQueueServiceImpl(new ObjectMapper());
        queueService.init();
    }

    private static <T> T any() {
        return Mockito.any();
    }

    @Test
    @DisplayName("AC-11: Team creation successfully records department association and department ID")
    void testTeamDepartmentAssociation() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Tier 3 Security Incident Team")
                .description("Specialized cybersecurity and trust response team")
                .department("TRUST_SAFETY")
                .departmentId("DEPT-TRUST-SAFETY")
                .scopeType("GLOBAL")
                .reason("Creating dedicated trust & safety specialist unit")
                .build();

        SupportTeamDto team = teamService.createTeam(req, "admin@hyrrapp.com");
        assertNotNull(team);
        assertEquals("TRUST_SAFETY", team.getDepartment());
        assertEquals("DEPT-TRUST-SAFETY", team.getDepartmentId());

        Optional<SupportTeamDto> fetched = teamService.getTeamById(team.getTeamId());
        assertTrue(fetched.isPresent());
        assertEquals("DEPT-TRUST-SAFETY", fetched.get().getDepartmentId());
    }

    @Test
    @DisplayName("AC-12: Specialist team membership addition and role assignment")
    void testSpecialistTeamMembership() {
        AddTeamMemberRequest req = AddTeamMemberRequest.builder()
                .userId(105L)
                .userEmail("sec.specialist@hyrrapp.com")
                .teamRole("SPECIALIST")
                .reason("Onboarded as security operations specialist")
                .build();

        SupportTeamMembershipDto mem = teamService.addTeamMember("STM-TECH-ESCALATIONS", req, "admin@hyrrapp.com");
        assertNotNull(mem);
        assertEquals(105L, mem.getUserId());
        assertEquals("SPECIALIST", mem.getTeamRole());
        assertEquals("ACTIVE", mem.getStatus());

        List<SupportTeamMembershipDto> members = teamService.getTeamMembers("STM-TECH-ESCALATIONS", "ACTIVE");
        assertTrue(members.stream().anyMatch(m -> m.getUserId().equals(105L)));
    }

    @Test
    @DisplayName("AC-13: Specialist queue creation with department, team and role requirements")
    void testSpecialistQueueCreationWithDepartmentAndTeam() {
        CreateSupportQueueRequest req = new CreateSupportQueueRequest();
        req.setQueueId("QUEUE-SECURITY-INCIDENTS");
        req.setName("Cybersecurity & Trust Incidents");
        req.setDescription("Sensitive queue for security escalation triaging");
        req.setScopeType("GLOBAL");
        req.setDepartmentId("DEPT-TRUST-SAFETY");
        req.setTeamId("STM-TECH-ESCALATIONS");
        req.setSpecialistRoleRequirement("SPECIALIST");

        SupportQueueDto queue = queueService.createQueue(req, 101L);
        assertNotNull(queue);
        assertEquals("QUEUE-SECURITY-INCIDENTS", queue.getQueueId());
        assertEquals("DEPT-TRUST-SAFETY", queue.getDepartmentId());
        assertEquals("STM-TECH-ESCALATIONS", queue.getTeamId());
        assertEquals("SPECIALIST", queue.getSpecialistRoleRequirement());
    }

    @Test
    @DisplayName("AC-14: Specialist queue membership assignment")
    void testSpecialistQueueMembershipAssignment() {
        AddQueueMemberRequest req = new AddQueueMemberRequest();
        req.setUserId(205L);
        req.setUserEmail("specialist205@hyrrapp.com");
        req.setUserName("Security Specialist 205");
        req.setRole("SPECIALIST");

        QueueMembershipDto mem = queueService.addQueueMember("QUEUE-TECHNICAL-ESCALATIONS", req, 101L);
        assertNotNull(mem);
        assertEquals(205L, mem.getUserId());
        assertEquals("SPECIALIST", mem.getRole());
        assertTrue(mem.isActive());

        assertTrue(queueService.isUserMemberOfQueue("QUEUE-TECHNICAL-ESCALATIONS", 205L));
    }

    @Test
    @DisplayName("AC-15: Safe deactivation guard rejects disabling the default system queue")
    void testDefaultQueueCannotBeDisabled() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                queueService.deleteOrDisableQueue("QUEUE-GENERAL-INTAKE", 101L)
        );
        assertTrue(ex.getMessage().contains("Cannot delete or disable the default system queue"));
    }
}

