package com.hyrrapp.modules.support.team;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.dto.CurrentAssignmentDto;
import com.hyrrapp.modules.support.assignment.dto.TicketOwnershipRecordDto;
import com.hyrrapp.modules.support.assignment.dto.TransferTicketRequest;
import com.hyrrapp.modules.support.assignment.dto.UnassignTicketRequest;
import com.hyrrapp.modules.support.assignment.service.impl.SupportAssignmentServiceImpl;
import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.queue.service.impl.SupportQueueServiceImpl;
import com.hyrrapp.modules.support.team.dto.*;
import com.hyrrapp.modules.support.team.service.impl.SupportTeamServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportTeamAndOrganizationalScopeTest {

    @Mock
    private SupportIdentityService supportIdentityService;

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportRoutingService routingService;

    @Mock
    private TicketHistoryService ticketHistoryService;

    private SupportTeamServiceImpl teamService;
    private SupportQueueServiceImpl queueService;
    private SupportAssignmentServiceImpl assignmentService;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        teamService = new SupportTeamServiceImpl(supportIdentityService);
        teamService.init();

        queueService = new SupportQueueServiceImpl(objectMapper);
        queueService.init();

        assignmentService = new SupportAssignmentServiceImpl(
                objectMapper, ticketService, queueService, routingService, ticketHistoryService, teamService
        );
        assignmentService.init();
    }

    @Nested
    @DisplayName("1. Team Creation & Scope Validation")
    class TeamCreationAndScopeTests {

        @Test
        @DisplayName("Create Global Team with valid parameters succeeds")
        void testCreateGlobalTeamSuccess() {
            CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                    .name("Global Platform SRE")
                    .description("Core reliability squad")
                    .department("TECHNICAL_OPERATIONS")
                    .scopeType("GLOBAL")
                    .reason("SRE operational tier")
                    .build();

            SupportTeamDto team = teamService.createTeam(req, "admin@hyrrapp.com");
            assertNotNull(team);
            assertNotNull(team.getTeamId());
            assertEquals("GLOBAL", team.getScopeType());
            assertNull(team.getScopeId());
            assertEquals("ACTIVE", team.getStatus());
        }

        @Test
        @DisplayName("Create Company Team with valid company scopeId succeeds")
        void testCreateCompanyTeamSuccess() {
            CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                    .name("Acme Dedicated Tier")
                    .description("Dedicated support for Acme Corp")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("COMPANY")
                    .scopeId("COMP-ACME-001")
                    .reason("Dedicated SLA agreement")
                    .build();

            SupportTeamDto team = teamService.createTeam(req, "admin@hyrrapp.com");
            assertNotNull(team);
            assertEquals("COMPANY", team.getScopeType());
            assertEquals("COMP-ACME-001", team.getScopeId());
            assertEquals("ACTIVE", team.getStatus());
        }

        @Test
        @DisplayName("Fail Closed: Company scope requires non-blank scopeId")
        void testCompanyScopeRequiresScopeId() {
            CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                    .name("Incomplete Company Team")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("COMPANY")
                    .scopeId("   ")
                    .reason("Invalid missing scope id")
                    .build();

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                    teamService.createTeam(req, "admin@hyrrapp.com")
            );
            assertTrue(ex.getMessage().contains("scopeId is required for COMPANY scoped teams"));
        }

        @Test
        @DisplayName("Fail Closed: Global scope must not have scopeId")
        void testGlobalScopeMustNotHaveScopeId() {
            CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                    .name("Invalid Global Team")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("GLOBAL")
                    .scopeId("SOME-COMP")
                    .reason("Invalid global team with scope id")
                    .build();

            IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () ->
                    teamService.createTeam(req, "admin@hyrrapp.com")
            );
            assertTrue(ex.getMessage().contains("scopeId must be null or blank for GLOBAL teams"));
        }

        @Test
        @DisplayName("Prevent duplicate team name in same scope")
        void testDuplicateTeamNameInSameScopeFails() {
            CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                    .name("Tier 1 Global Intake & Triage")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("GLOBAL")
                    .reason("Duplicate test")
                    .build();

            assertThrows(IllegalArgumentException.class, () ->
                    teamService.createTeam(req, "admin@hyrrapp.com")
            );
        }

        @Test
        @DisplayName("Same team name allowed in different company scopes")
        void testSameTeamNameInDifferentScopesAllowed() {
            CreateSupportTeamRequest req1 = CreateSupportTeamRequest.builder()
                    .name("Dedicated Support Squad")
                    .description("Alpha team description")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("COMPANY")
                    .scopeId("COMP-ALPHA")
                    .reason("Alpha team")
                    .build();

            CreateSupportTeamRequest req2 = CreateSupportTeamRequest.builder()
                    .name("Dedicated Support Squad")
                    .description("Beta team description")
                    .department("CUSTOMER_SUPPORT")
                    .scopeType("COMPANY")
                    .scopeId("COMP-BETA")
                    .reason("Beta team")
                    .build();

            SupportTeamDto team1 = teamService.createTeam(req1, "admin@hyrrapp.com");
            SupportTeamDto team2 = teamService.createTeam(req2, "admin@hyrrapp.com");

            assertNotNull(team1);
            assertNotNull(team2);
            assertNotEquals(team1.getTeamId(), team2.getTeamId());
        }
    }

    @Nested
    @DisplayName("2. Team Membership Lifecycle & Querying")
    class TeamMembershipLifecycleTests {

        @Test
        @DisplayName("Add member to team and verify active membership")
        void testAddMemberSuccess() {
            AddTeamMemberRequest req = AddTeamMemberRequest.builder()
                    .userId(99L)
                    .userEmail("specialist.new@hyrrapp.com")
                    .teamRole("SPECIALIST")
                    .reason("Onboarding to team")
                    .build();

            SupportTeamMembershipDto member = teamService.addTeamMember("STM-GLOBAL-TIER1", req, "admin@hyrrapp.com");
            assertNotNull(member);
            assertEquals("STM-GLOBAL-TIER1", member.getTeamId());
            assertEquals(99L, member.getUserId());
            assertEquals("ACTIVE", member.getStatus());

            assertTrue(teamService.isUserMemberOfTeam(99L, "STM-GLOBAL-TIER1"));
        }

        @Test
        @DisplayName("Prevent duplicate active membership for user in same team")
        void testDuplicateActiveMemberFails() {
            AddTeamMemberRequest req = AddTeamMemberRequest.builder()
                    .userId(2L) // User 2 is in STM-GLOBAL-TIER1 in default catalog
                    .userEmail("lead.support@hyrrapp.com")
                    .teamRole("MEMBER")
                    .reason("Duplicate addition")
                    .build();

            assertThrows(IllegalArgumentException.class, () ->
                    teamService.addTeamMember("STM-GLOBAL-TIER1", req, "admin@hyrrapp.com")
            );
        }

        @Test
        @DisplayName("Suspended or removed member is not an active member")
        void testSuspendedOrRemovedMemberStatus() {
            // Add a new member to STM-GLOBAL-TIER1 so we have its membershipId
            AddTeamMemberRequest addReq = AddTeamMemberRequest.builder()
                    .userId(88L)
                    .userEmail("audited.agent@hyrrapp.com")
                    .teamRole("MEMBER")
                    .reason("Testing lifecycle")
                    .build();
            SupportTeamMembershipDto member = teamService.addTeamMember("STM-GLOBAL-TIER1", addReq, "admin@hyrrapp.com");
            String memId = member.getMembershipId();
            assertTrue(teamService.isUserMemberOfTeam(88L, "STM-GLOBAL-TIER1"));

            // Suspend member
            UpdateTeamMemberStatusRequest suspendReq = new UpdateTeamMemberStatusRequest("SUSPENDED", "Under internal audit");
            teamService.updateMemberStatus("STM-GLOBAL-TIER1", memId, suspendReq, "manager@hyrrapp.com");

            assertFalse(teamService.isUserMemberOfTeam(88L, "STM-GLOBAL-TIER1"));

            // Remove member (terminal)
            UpdateTeamMemberStatusRequest removeReq = new UpdateTeamMemberStatusRequest("REMOVED", "Left department");
            teamService.updateMemberStatus("STM-GLOBAL-TIER1", memId, removeReq, "manager@hyrrapp.com");

            assertFalse(teamService.isUserMemberOfTeam(88L, "STM-GLOBAL-TIER1"));
        }
    }

    @Nested
    @DisplayName("3. Organizational Scope & Access Boundaries")
    class ScopeAndAccessBoundaryTests {

        @Test
        @DisplayName("Global role grant allows access to global teams")
        void testGlobalRoleAllowsGlobalTeamAccess() {
            // User 2 is an active member in STM-GLOBAL-TIER1
            SupportRoleAssignmentDto globalRole = SupportRoleAssignmentDto.builder()
                    .userId(2L)
                    .supportRole("ROLE_SUPPORT_AGENT")
                    .scopeType("GLOBAL")
                    .status("ACTIVE")
                    .build();

            when(supportIdentityService.getAssignments("ACTIVE", null, null)).thenReturn(List.of(globalRole));

            assertTrue(teamService.canUserAccessTeamScope(2L, "STM-GLOBAL-TIER1"));
        }

        @Test
        @DisplayName("Matching company role grant allows access to company team")
        void testCompanyRoleAllowsMatchingCompanyTeamAccess() {
            // User 6 is an active member in STM-ACME-DEDICATED
            SupportRoleAssignmentDto companyRole = SupportRoleAssignmentDto.builder()
                    .userId(6L)
                    .supportRole("ROLE_SUPPORT_AGENT")
                    .scopeType("COMPANY")
                    .scopeId("COMP-ACME-CORP")
                    .status("ACTIVE")
                    .build();

            when(supportIdentityService.getAssignments("ACTIVE", null, null)).thenReturn(List.of(companyRole));

            assertTrue(teamService.canUserAccessTeamScope(6L, "STM-ACME-DEDICATED"));
        }

        @Test
        @DisplayName("Cross-tenant isolation: Foreign company role cannot access company team")
        void testForeignCompanyRoleDeniedAccessToCompanyTeam() {
            // User 6 is a member of STM-ACME-DEDICATED, but assigned foreign company scope
            SupportRoleAssignmentDto foreignRole = SupportRoleAssignmentDto.builder()
                    .userId(6L)
                    .supportRole("ROLE_SUPPORT_AGENT")
                    .scopeType("COMPANY")
                    .scopeId("COMP-OTHER-999") // Different company
                    .status("ACTIVE")
                    .build();

            when(supportIdentityService.getAssignments("ACTIVE", null, null)).thenReturn(List.of(foreignRole));

            assertFalse(teamService.canUserAccessTeamScope(6L, "STM-ACME-DEDICATED"));
        }

        @Test
        @DisplayName("Expired or inactive role grant denies access")
        void testInactiveRoleDeniesAccess() {
            // User 2 is a member, but has no active role assignments
            when(supportIdentityService.getAssignments("ACTIVE", null, null)).thenReturn(Collections.emptyList());

            assertFalse(teamService.canUserAccessTeamScope(2L, "STM-GLOBAL-TIER1"));
        }
    }

    @Nested
    @DisplayName("4. Ticket Assignment & Team Membership Integration")
    class TicketAssignmentIntegrationTests {

        private TicketDto buildTestTicket(String reference, String companyId, String queueId, String teamId) {
            TicketDto ticket = new TicketDto();
            ticket.setId(101L);
            ticket.setPublicReference(reference);
            ticket.setCompanyId(companyId);
            ticket.setAssignedQueueId(queueId);
            ticket.setAssignedTeamId(teamId);
            ticket.setStatus("OPEN");
            ticket.setVersion(1L);
            ticket.setCreatedAt(Instant.now());
            ticket.setUpdatedAt(Instant.now());
            return ticket;
        }

        @Test
        @DisplayName("Assign ticket with valid team succeeds when agent is active member")
        void testAssignTicketWithValidTeamAndMember() {
            TicketDto ticket = buildTestTicket("TCK-2026-0001", "GLOBAL", "QUEUE-GENERAL-INTAKE", "STM-GLOBAL-TIER1");
            when(ticketService.findTicketByReference("TCK-2026-0001")).thenReturn(Optional.of(ticket));

            // Ensure agent 101 is registered as an active member in STM-GLOBAL-TIER1
            teamService.addTeamMember("STM-GLOBAL-TIER1", AddTeamMemberRequest.builder()
                    .userId(101L)
                    .userEmail("agent@hyrrapp.com")
                    .teamRole("MEMBER")
                    .reason("Enrolling agent 101 to tier 1")
                    .build(), "admin@hyrrapp.com");

            AssignTicketRequest request = new AssignTicketRequest(101L, "STM-GLOBAL-TIER1", "Assigning to tier 1 agent", 1L);

            CurrentAssignmentDto assignment = assignmentService.assignTicket("TCK-2026-0001", request, 999L, "lead@hyrrapp.com");

            assertNotNull(assignment);
            assertEquals(101L, assignment.getAssignedAgentId());
            assertEquals("STM-GLOBAL-TIER1", assignment.getAssignedTeamId());
            assertEquals("Tier 1 Global Intake & Triage", assignment.getAssignedTeamName());
        }

        @Test
        @DisplayName("Assign ticket fails when agent is NOT a member of specified team")
        void testAssignTicketFailsWhenAgentNotMemberOfTeam() {
            TicketDto ticket = buildTestTicket("TCK-2026-0002", "COMP-ACME-CORP", "QUEUE-GENERAL-INTAKE", null);
            when(ticketService.findTicketByReference("TCK-2026-0002")).thenReturn(Optional.of(ticket));

            // Agent 101 is NOT a member of STM-ACME-DEDICATED
            AssignTicketRequest request = new AssignTicketRequest(101L, "STM-ACME-DEDICATED", "Attempt cross-team assignment", 1L);

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    assignmentService.assignTicket("TCK-2026-0002", request, 999L, "lead@hyrrapp.com")
            );
            assertTrue(ex.getMessage().contains("is not an active member of"));
        }

        @Test
        @DisplayName("Assign ticket fails when target team belongs to a different company")
        void testAssignTicketFailsWhenTeamCompanyMismatch() {
            // Ticket belongs to COMP-XYZ
            TicketDto ticket = buildTestTicket("TCK-2026-0003", "COMP-XYZ", "QUEUE-GENERAL-INTAKE", null);
            when(ticketService.findTicketByReference("TCK-2026-0003")).thenReturn(Optional.of(ticket));

            // STM-ACME-DEDICATED belongs to COMP-ACME-CORP
            AssignTicketRequest request = new AssignTicketRequest(105L, "STM-ACME-DEDICATED", "Mismatched company assignment", 1L);

            AccessDeniedException ex = assertThrows(AccessDeniedException.class, () ->
                    assignmentService.assignTicket("TCK-2026-0003", request, 999L, "lead@hyrrapp.com")
            );
            assertTrue(ex.getMessage().contains("does not match ticket company"));
        }

        @Test
        @DisplayName("Transfer ticket cross-team records TRANSFER_TEAM in ownership history")
        void testTransferTicketCrossTeamRecordsHistory() {
            TicketDto ticket = buildTestTicket("TCK-2026-0004", "GLOBAL", "QUEUE-GENERAL-INTAKE", "STM-GLOBAL-TIER1");
            ticket.setAssignedAgentId(101L);
            ticket.setAssignedAgentEmail("agent@hyrrapp.com");
            ticket.setAssignedAgentName("Sarah Agent");
            when(ticketService.findTicketByReference("TCK-2026-0004")).thenReturn(Optional.of(ticket));

            // Ensure agent 104 is a member of STM-TECH-ESCALATIONS
            teamService.addTeamMember("STM-TECH-ESCALATIONS", AddTeamMemberRequest.builder()
                    .userId(104L)
                    .userEmail("lead.agent@hyrrapp.com")
                    .teamRole("SPECIALIST")
                    .reason("Enrolling lead to escalations")
                    .build(), "admin@hyrrapp.com");

            // Transfer to agent 104 in STM-TECH-ESCALATIONS
            TransferTicketRequest req = new TransferTicketRequest(
                    104L, "QUEUE-GENERAL-INTAKE", "STM-TECH-ESCALATIONS", "Escalating to technical operations", "Needs DB deep-dive", 1L
            );

            CurrentAssignmentDto assignment = assignmentService.transferTicket("TCK-2026-0004", req, 999L, "lead@hyrrapp.com");

            assertNotNull(assignment);
            assertEquals(104L, assignment.getAssignedAgentId());
            assertEquals("STM-TECH-ESCALATIONS", assignment.getAssignedTeamId());

            List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("TCK-2026-0004");
            assertFalse(history.isEmpty());
            TicketOwnershipRecordDto record = history.get(history.size() - 1);
            assertEquals("TRANSFER_TEAM", record.getOperationType());
            assertEquals("STM-GLOBAL-TIER1", record.getPreviousTeamId());
            assertEquals("STM-TECH-ESCALATIONS", record.getNewTeamId());
        }

        @Test
        @DisplayName("Unassign preserves team assignment and records UNASSIGN")
        void testUnassignPreservesTeam() {
            TicketDto ticket = buildTestTicket("TCK-2026-0005", "GLOBAL", "QUEUE-GENERAL-INTAKE", "STM-GLOBAL-TIER1");
            ticket.setAssignedAgentId(101L);
            ticket.setAssignedAgentEmail("agent@hyrrapp.com");
            ticket.setAssignedAgentName("Sarah Agent");
            when(ticketService.findTicketByReference("TCK-2026-0005")).thenReturn(Optional.of(ticket));

            UnassignTicketRequest req = new UnassignTicketRequest("Re-pooling to team queue", 1L);

            CurrentAssignmentDto assignment = assignmentService.unassignTicket("TCK-2026-0005", req, 999L, "lead@hyrrapp.com");

            assertNotNull(assignment);
            assertNull(assignment.getAssignedAgentId());
            assertEquals("STM-GLOBAL-TIER1", assignment.getAssignedTeamId());

            List<TicketOwnershipRecordDto> history = assignmentService.getOwnershipHistory("TCK-2026-0005");
            assertFalse(history.isEmpty());
            TicketOwnershipRecordDto record = history.get(history.size() - 1);
            assertEquals("UNASSIGN", record.getOperationType());
            assertEquals("STM-GLOBAL-TIER1", record.getPreviousTeamId());
            assertEquals("STM-GLOBAL-TIER1", record.getNewTeamId());
        }
    }
}
