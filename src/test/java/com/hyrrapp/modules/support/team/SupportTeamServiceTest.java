package com.hyrrapp.modules.support.team;

import com.hyrrapp.modules.support.identity.dto.SupportRoleAssignmentDto;
import com.hyrrapp.modules.support.identity.service.SupportIdentityService;
import com.hyrrapp.modules.support.team.dto.*;
import com.hyrrapp.modules.support.team.service.impl.SupportTeamServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportTeamServiceTest {

    @Mock
    private SupportIdentityService supportIdentityService;

    private SupportTeamServiceImpl teamService;

    @BeforeEach
    void setUp() {
        teamService = new SupportTeamServiceImpl(supportIdentityService);
        teamService.init();
    }

    @Test
    @DisplayName("Catalog Initialization & Summary Metrics")
    void testCatalogInitializationAndSummary() {
        SupportTeamSummaryDto summary = teamService.getSummary();
        assertNotNull(summary);
        assertTrue(summary.getTotalTeams() >= 5);
        assertTrue(summary.getActiveTeams() >= 5);
        assertTrue(summary.getTotalMemberships() >= 5);
        assertTrue(summary.getAvailableDepartments().contains("CUSTOMER_SUPPORT"));
        assertTrue(summary.getAvailableDepartments().contains("TECHNICAL_OPERATIONS"));

        List<SupportTeamDto> allTeams = teamService.getTeams(null, null, null);
        assertFalse(allTeams.isEmpty());
    }

    @Test
    @DisplayName("Create Global Support Team Success")
    void testCreateGlobalTeamSuccess() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("New Global Security Squad")
                .description("Specialized incident response team")
                .department("TECHNICAL_OPERATIONS")
                .scopeType("GLOBAL")
                .managerUserId(2L)
                .managerEmail("lead.support@hyrrapp.com")
                .reason("Forming dedicated security tier")
                .build();

        SupportTeamDto created = teamService.createTeam(req, "admin@hyrrapp.com");
        assertNotNull(created);
        assertNotNull(created.getTeamId());
        assertEquals("New Global Security Squad", created.getName());
        assertEquals("ACTIVE", created.getStatus());
        assertEquals(0, created.getActiveMemberCount());
    }

    @Test
    @DisplayName("Create Duplicate Team Name in Same Scope Fails")
    void testCreateDuplicateTeamNameFails() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Tier 1 Global Intake & Triage")
                .description("Duplicate name test")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .reason("Testing duplicate rejection")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                teamService.createTeam(req, "admin@hyrrapp.com")
        );
    }

    @Test
    @DisplayName("Company-Scoped Team Requires Non-Blank ScopeId")
    void testCompanyScopeRequiresScopeId() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Acme Dedicated Team B")
                .description("Missing scopeId test")
                .department("ENTERPRISE_ACCOUNTS")
                .scopeType("COMPANY")
                .scopeId(null)
                .reason("Testing missing company id")
                .build();

        assertThrows(IllegalArgumentException.class, () ->
                teamService.createTeam(req, "admin@hyrrapp.com")
        );
    }

    @Test
    @DisplayName("Add Member to Team and Prevent Duplicate Active Membership")
    void testAddMemberSuccessAndDuplicatePrevention() {
        when(supportIdentityService.getAssignments("ACTIVE", null, null))
                .thenReturn(List.of(SupportRoleAssignmentDto.builder()
                        .userId(99L)
                        .userEmail("agent99@hyrrapp.com")
                        .supportRole("SUPPORT_AGENT")
                        .status("ACTIVE")
                        .build()));

        AddTeamMemberRequest addReq = AddTeamMemberRequest.builder()
                .userId(99L)
                .userEmail("agent99@hyrrapp.com")
                .teamRole("MEMBER")
                .reason("New agent assignment to Tier 1")
                .build();

        SupportTeamMembershipDto member = teamService.addTeamMember("STM-GLOBAL-TIER1", addReq, "admin@hyrrapp.com");
        assertNotNull(member);
        assertEquals(99L, member.getUserId());
        assertEquals("ACTIVE", member.getStatus());

        // Attempt duplicate addition
        assertThrows(IllegalArgumentException.class, () ->
                teamService.addTeamMember("STM-GLOBAL-TIER1", addReq, "admin@hyrrapp.com")
        );
    }

    @Test
    @DisplayName("Membership Lifecycle: Active -> Suspended -> Active -> Removed (Terminal)")
    void testMembershipStatusTransitionLifecycle() {
        AddTeamMemberRequest addReq = AddTeamMemberRequest.builder()
                .userId(88L)
                .userEmail("agent88@hyrrapp.com")
                .teamRole("SPECIALIST")
                .reason("Onboarding agent 88")
                .build();

        SupportTeamMembershipDto member = teamService.addTeamMember("STM-TECH-ESCALATIONS", addReq, "admin@hyrrapp.com");
        String memId = member.getMembershipId();

        // Suspend
        Optional<SupportTeamMembershipDto> suspended = teamService.updateMemberStatus(
                "STM-TECH-ESCALATIONS", memId,
                new UpdateTeamMemberStatusRequest("SUSPENDED", "Temporary medical leave"),
                "admin@hyrrapp.com"
        );
        assertTrue(suspended.isPresent());
        assertEquals("SUSPENDED", suspended.get().getStatus());

        // Reinstate
        Optional<SupportTeamMembershipDto> reinstated = teamService.updateMemberStatus(
                "STM-TECH-ESCALATIONS", memId,
                new UpdateTeamMemberStatusRequest("ACTIVE", "Returned to duty"),
                "admin@hyrrapp.com"
        );
        assertTrue(reinstated.isPresent());
        assertEquals("ACTIVE", reinstated.get().getStatus());

        // Remove
        Optional<SupportTeamMembershipDto> removed = teamService.updateMemberStatus(
                "STM-TECH-ESCALATIONS", memId,
                new UpdateTeamMemberStatusRequest("REMOVED", "Transferred to different department"),
                "admin@hyrrapp.com"
        );
        assertTrue(removed.isPresent());
        assertEquals("REMOVED", removed.get().getStatus());

        // Reactivating a REMOVED membership must fail (Terminal state)
        assertThrows(IllegalStateException.class, () ->
                teamService.updateMemberStatus(
                        "STM-TECH-ESCALATIONS", memId,
                        new UpdateTeamMemberStatusRequest("ACTIVE", "Trying to reactivate removed"),
                        "admin@hyrrapp.com"
                )
        );
    }

    @Test
    @DisplayName("Team Status Lifecycle: Active -> Inactive -> Archived (Terminal)")
    void testTeamStatusLifecycleAndArchive() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Temporary Pilot Support Squad")
                .description("Pilot sprint team")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .reason("Pilot sprint formation")
                .build();

        SupportTeamDto team = teamService.createTeam(req, "admin@hyrrapp.com");
        String teamId = team.getTeamId();

        // Deactivate
        Optional<SupportTeamDto> deactivated = teamService.updateTeamStatus(
                teamId,
                new UpdateSupportTeamStatusRequest("INACTIVE", "Sprint ended"),
                "admin@hyrrapp.com"
        );
        assertTrue(deactivated.isPresent());
        assertEquals("INACTIVE", deactivated.get().getStatus());

        // Archive
        Optional<SupportTeamDto> archived = teamService.updateTeamStatus(
                teamId,
                new UpdateSupportTeamStatusRequest("ARCHIVED", "Archiving pilot permanently"),
                "admin@hyrrapp.com"
        );
        assertTrue(archived.isPresent());
        assertEquals("ARCHIVED", archived.get().getStatus());

        // Transitioning an archived team must fail
        assertThrows(IllegalStateException.class, () ->
                teamService.updateTeamStatus(
                        teamId,
                        new UpdateSupportTeamStatusRequest("ACTIVE", "Attempting to unarchive"),
                        "admin@hyrrapp.com"
                )
        );
    }

    @Test
    @DisplayName("Cannot Add Member to Archived Team")
    void testCannotAddMemberToArchivedTeam() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Legacy Deprecated Team")
                .description("Old team")
                .department("CUSTOMER_SUPPORT")
                .scopeType("GLOBAL")
                .reason("Creating for archive test")
                .build();

        SupportTeamDto team = teamService.createTeam(req, "admin@hyrrapp.com");
        teamService.updateTeamStatus(team.getTeamId(), new UpdateSupportTeamStatusRequest("ARCHIVED", "Archived"), "admin@hyrrapp.com");

        AddTeamMemberRequest addReq = AddTeamMemberRequest.builder()
                .userId(101L)
                .userEmail("test@hyrrapp.com")
                .reason("Attempting add to archived")
                .build();

        assertThrows(IllegalStateException.class, () ->
                teamService.addTeamMember(team.getTeamId(), addReq, "admin@hyrrapp.com")
        );
    }

    @Test
    @DisplayName("Scope Access Validation: Global vs Company Isolation")
    void testScopeAccessValidationGlobalVsCompany() {
        // User 4 has GLOBAL role assignment and is member of STM-GLOBAL-TIER1
        when(supportIdentityService.getAssignments("ACTIVE", null, null))
                .thenReturn(List.of(
                        SupportRoleAssignmentDto.builder()
                                .userId(4L)
                                .supportRole("SUPPORT_AGENT")
                                .scopeType("GLOBAL")
                                .status("ACTIVE")
                                .build(),
                        SupportRoleAssignmentDto.builder()
                                .userId(6L)
                                .supportRole("SUPPORT_AGENT")
                                .scopeType("COMPANY")
                                .scopeId("COMP-ACME-CORP")
                                .status("ACTIVE")
                                .build()
                ));

        // User 4 is member of global team -> permitted
        assertTrue(teamService.canUserAccessTeamScope(4L, "STM-GLOBAL-TIER1"));

        // User 6 is member of STM-ACME-DEDICATED (company scope matches) -> permitted
        assertTrue(teamService.canUserAccessTeamScope(6L, "STM-ACME-DEDICATED"));

        // User 6 is NOT permitted on a global team because their assignment is COMPANY scoped
        assertFalse(teamService.canUserAccessTeamScope(6L, "STM-GLOBAL-TIER1"));
    }

    @Test
    @DisplayName("Audit Log Recorded on Mutations")
    void testAuditLogRecordedOnMutations() {
        CreateSupportTeamRequest req = CreateSupportTeamRequest.builder()
                .name("Audit Verified Support Squad")
                .description("Team to verify audit logging")
                .department("COMPLIANCE")
                .scopeType("GLOBAL")
                .reason("Compliance testing justification")
                .build();

        SupportTeamDto created = teamService.createTeam(req, "auditor@hyrrapp.com");
        List<SupportTeamAuditLogDto> audits = teamService.getTeamAuditHistory(created.getTeamId());

        assertFalse(audits.isEmpty());
        assertEquals("TEAM_CREATED", audits.get(0).getAction());
        assertEquals("auditor@hyrrapp.com", audits.get(0).getActingAdmin());
    }
}

