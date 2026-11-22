package com.hyrrapp.modules.support.ticket;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.authorization.service.SupportAuthorizationService;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.tenant.service.TenantSecurityBoundaryService;
import com.hyrrapp.modules.support.tenant.service.SupportCompanyMembershipService;
import com.hyrrapp.modules.support.ticket.dto.*;
import com.hyrrapp.modules.support.ticket.service.impl.SupportTicketServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class SupportTicketServiceTest {

    @Mock
    private SupportAuthorizationService supportAuthorizationService;

    @Mock
    private SupportTeamService supportTeamService;

    @Mock
    private TenantSecurityBoundaryService tenantSecurityBoundaryService;

    @Mock
    private SupportCompanyMembershipService supportCompanyMembershipService;

    @InjectMocks
    private SupportTicketServiceImpl ticketService;

    @BeforeEach
    void setUp() {
        lenient().when(supportAuthorizationService.hasPermission(anyLong(), anyString())).thenReturn(false);
        lenient().when(supportTeamService.canUserAccessTeamScope(anyLong(), anyString())).thenReturn(false);
        ticketService.setSupportCompanyMembershipService(supportCompanyMembershipService);
        lenient().doNothing().when(supportCompanyMembershipService).requireMembership(anyLong(), anyString());
        ticketService.init();
    }

    @Test
    @DisplayName("Test 1: Initialization loads baseline catalog and produces accurate summary metrics")
    void testInitializationAndSummaryMetrics() {
        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary).isNotNull();
        assertThat(summary.getTotalTickets()).isGreaterThanOrEqualTo(1);
        assertThat(summary.getOpenTickets()).isGreaterThanOrEqualTo(1);
        assertThat(summary.getReferenceCollisionCount()).isZero();
        assertThat(summary.getReferenceGenerationPolicy()).containsKey("prefix");
        assertThat(summary.getReferenceGenerationPolicy().get("prefix")).isEqualTo("HIRR-");
        assertThat(summary.getSecurityInvariants()).isNotEmpty();
    }

    @Test
    @DisplayName("Test 2: Ticket creation generates collision-resistant reference and assigns OPEN status")
    void testCreateTicket_GeneratesCollisionResistantReference_AssignsOpenStatus() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Payment gateway webhook timeout")
                .description("Webhook endpoints are timing out during invoice generation on ACME tenant.")
                .priority("HIGH")
                .channel("WEB_PORTAL")
                .build();

        TicketDto created = ticketService.createTicket(request, 10L, "customer@acme.com", "Jane Doe", "192.168.1.1");

        assertThat(created).isNotNull();
        assertThat(created.getId()).isNotNull();
        assertThat(created.getPublicReference()).startsWith("HIRR-");
        assertThat(created.getPublicReference()).hasSize(13); // "HIRR-" (5) + 8 chars
        assertThat(created.getStatus()).isEqualTo("OPEN");
        assertThat(created.getPriority()).isEqualTo("HIGH");
        assertThat(created.getRequesterUserId()).isEqualTo(10L);
        assertThat(created.getRequesterEmail()).isEqualTo("customer@acme.com");
        assertThat(created.getVersion()).isZero();

        // Verify ticket can be found in summary
        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary.getTotalTickets()).isGreaterThanOrEqualTo(2);
    }

    @Test
    @DisplayName("Test 3: Ticket creation rejects invalid subject or description")
    void testCreateTicket_ValidatesInputLength() {
        CreateTicketRequest shortSubject = CreateTicketRequest.builder()
                .subject("ab")
                .description("Valid description that meets length requirements.")
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(shortSubject, 10L, "u@h.com", "U", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("subject must be at least 3 characters");

        CreateTicketRequest shortDesc = CreateTicketRequest.builder()
                .subject("Valid Subject")
                .description("short")
                .build();

        assertThatThrownBy(() -> ticketService.createTicket(shortDesc, 10L, "u@h.com", "U", "127.0.0.1"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("description must be at least 10 characters");
    }

    @Test
    @DisplayName("Test 4: Ticket creation associates company tenant scope when provided")
    void testCreateTicket_AssociatesCompanyScope_WhenProvided() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("SSO integration SAML signature failure")
                .description("SAML assertion validation failed with expired certificate on tenant COMP-ENTERPRISE-01.")
                .companyId("COMP-ENTERPRISE-01")
                .build();

        TicketDto created = ticketService.createTicket(req, 15L, "admin@enterprise.com", "Enterprise Admin", "10.0.0.1");

        assertThat(created.getCompanyId()).isEqualTo("COMP-ENTERPRISE-01");

        TicketSummaryDto summary = ticketService.getSummary();
        assertThat(summary.getCompanyTickets()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Company-scoped ticket creation delegates membership enforcement before saving")
    void testCreateTicket_RequiresVerifiedCompanyMembership() {
        CreateTicketRequest request = CreateTicketRequest.builder()
                .subject("Unauthorized tenant assignment")
                .description("Attempt to attach this ticket to a company without membership proof.")
                .companyId("COMP-42")
                .build();
        org.mockito.Mockito.doThrow(new org.springframework.security.access.AccessDeniedException("denied"))
                .when(supportCompanyMembershipService).requireMembership(22L, "COMP-42");

        assertThatThrownBy(() -> ticketService.createTicket(request, 22L, "u@example.com", "User", "127.0.0.1"))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    @DisplayName("Test 5: Unique reference generator conforms to format and Crockford-style alphabet")
    void testGenerateUniqueReference_FormatAndAlphabet() {
        String regex = "^HIRR-[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}$";
        for (int i = 0; i < 50; i++) {
            String ref = ticketService.generateUniqueReference();
            assertThat(ref).matches(regex);
        }
    }

    @Test
    @DisplayName("Test 6: Requester owner can retrieve their ticket by public reference")
    void testGetTicketByReference_OwnerCanAccess() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Cannot reset password via magic link")
                .description("Magic link email does not arrive after clicking forgot password.")
                .build();

        TicketDto created = ticketService.createTicket(req, 20L, "user20@hyrrapp.com", "User Twenty", "127.0.0.1");

        TicketDto retrieved = ticketService.getTicketByReference(created.getPublicReference(), 20L, "user20@hyrrapp.com", false, "127.0.0.1");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getId()).isEqualTo(created.getId());
        assertThat(retrieved.getPublicReference()).isEqualTo(created.getPublicReference());
    }

    @Test
    @DisplayName("Test 7: Anti-IDOR enforcement throws 404 Not Found for non-owner caller without agent rights")
    void testGetTicketByReference_AntiIdorRejection_Throws404ForNonOwner() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Confidential salary dispute")
                .description("Discrepancy in monthly referral payout for October payroll.")
                .build();

        TicketDto created = ticketService.createTicket(req, 30L, "confidential@acme.com", "Confidential User", "127.0.0.1");

        // User 99 attempts to retrieve ticket owned by 30
        assertThatThrownBy(() -> ticketService.getTicketByReference(created.getPublicReference(), 99L, "attacker@external.com", false, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(created.getPublicReference());
    }

    @Test
    @DisplayName("Test 8: Support agent with company scope can retrieve ticket")
    void testGetTicketByReference_SupportAgentWithCompanyScopeCanAccess() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Billing invoice discrepancy")
                .description("Invoice #4029 reflects incorrect tax deduction for COMP-FINTECH.")
                .companyId("COMP-FINTECH")
                .build();

        TicketDto created = ticketService.createTicket(req, 40L, "finance@fintech.com", "Finance User", "127.0.0.1");

        // Configure agent scope
        lenient().when(supportAuthorizationService.hasPermission(50L, "PERM-SUPPORT-READ")).thenReturn(true);
        lenient().when(supportTeamService.canUserAccessTeamScope(50L, "COMP-FINTECH")).thenReturn(true);

        TicketDto retrieved = ticketService.getTicketByReference(created.getPublicReference(), 50L, "agent50@hyrrapp.com", true, "127.0.0.1");
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.getId()).isEqualTo(created.getId());
    }

    @Test
    @DisplayName("Ticket reads fail closed when support permission or team scope cannot be verified")
    void testGetTicketByReference_FailsClosedWhenSupportAuthorizationDependenciesAreMissing() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Company support access check")
                .description("A scoped support agent must have permission and a verified company team scope.")
                .companyId("COMP-FINTECH")
                .build();
        TicketDto created = ticketService.createTicket(req, 40L, "finance@fintech.com", "Finance User", "127.0.0.1");

        ReflectionTestUtils.setField(ticketService, "supportAuthorizationService", null);
        lenient().when(supportTeamService.canUserAccessTeamScope(50L, "COMP-FINTECH")).thenReturn(true);

        assertThatThrownBy(() -> ticketService.getTicketByReference(
                created.getPublicReference(), 50L, "agent50@hyrrapp.com", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Company-scoped ticket reads fail closed when team membership cannot be checked")
    void testGetTicketByReference_FailsClosedWhenTeamScopeServiceIsMissing() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Company support scope check")
                .description("A support agent must be assigned to the ticket company before reading it.")
                .companyId("COMP-FINTECH")
                .build();
        TicketDto created = ticketService.createTicket(req, 40L, "finance@fintech.com", "Finance User", "127.0.0.1");

        lenient().when(supportAuthorizationService.hasPermission(50L, "PERM-SUPPORT-READ")).thenReturn(true);
        ReflectionTestUtils.setField(ticketService, "supportTeamService", null);

        assertThatThrownBy(() -> ticketService.getTicketByReference(
                created.getPublicReference(), 50L, "agent50@hyrrapp.com", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    @DisplayName("Test 9: Non-existent reference throws ResourceNotFoundException")
    void testGetTicketByReference_NonExistentReference_ThrowsNotFound() {
        assertThatThrownBy(() -> ticketService.getTicketByReference("HIRR-NONEXIST", 1L, "admin@hyrrapp.com", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("HIRR-NONEXIST");
    }

    @Test
    @DisplayName("Test 10: Requester ticket query filters strictly to caller's tickets")
    void testGetRequesterTickets_FiltersStrictlyByCaller() {
        CreateTicketRequest req1 = CreateTicketRequest.builder()
                .subject("First ticket for requester 60")
                .description("Detailed description for first ticket.")
                .build();
        CreateTicketRequest req2 = CreateTicketRequest.builder()
                .subject("Second ticket for requester 60")
                .description("Detailed description for second ticket.")
                .build();
        CreateTicketRequest reqOther = CreateTicketRequest.builder()
                .subject("Ticket for requester 70")
                .description("Detailed description for requester 70.")
                .build();

        ticketService.createTicket(req1, 60L, "user60@hyrrapp.com", "User 60", "127.0.0.1");
        ticketService.createTicket(req2, 60L, "user60@hyrrapp.com", "User 60", "127.0.0.1");
        ticketService.createTicket(reqOther, 70L, "user70@hyrrapp.com", "User 70", "127.0.0.1");

        TicketPageResponse<TicketDto> page = ticketService.getRequesterTickets(60L, 0, 10, null);
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getItems()).allMatch(t -> t.getRequesterUserId().equals(60L));
    }

    @Test
    @DisplayName("Requester search returns bounded database-style pages while metrics cover all matching tickets")
    void requesterSearchIsBoundedAndMetricsAreNotPageLimited() {
        for (int i = 0; i < 105; i++) {
            ticketService.createTicket(CreateTicketRequest.builder()
                    .subject("Portal ticket " + i)
                    .description("Customer portal pagination test ticket number " + i + ".")
                    .companyId("COMP-PORTAL")
                    .build(), 6060L, "portal@example.test", "Portal User", "127.0.0.1");
        }

        var page = ticketService.searchRequesterTickets(6060L, "COMP-PORTAL", "OPEN", null,
                null, null, null, "Portal ticket", "updatedAt", false, 0, 500);
        var metrics = ticketService.getRequesterTicketMetrics(6060L, "COMP-PORTAL");

        assertThat(page.getItems()).hasSize(100);
        assertThat(page.getSize()).isEqualTo(100);
        assertThat(page.getTotalElements()).isEqualTo(105);
        assertThat(page.isHasNext()).isTrue();
        assertThat(metrics.totalTickets()).isEqualTo(105);
        assertThat(metrics.openTickets()).isEqualTo(105);
        assertThat(ticketService.getRequesterCompanyIds(6060L)).containsExactly("COMP-PORTAL");
    }

    @Test
    @DisplayName("Test 11: Agent ticket listing filters by status and company")
    void testGetAgentTickets_FiltersByCompanyAndStatus() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("ACME infrastructure warning")
                .description("Redis cache memory warning on dedicated ACME node.")
                .companyId("COMP-ACME")
                .build();

        ticketService.createTicket(req, 80L, "sysadmin@acme.com", "SysAdmin", "127.0.0.1");

        // Query with global agent scope
        TicketPageResponse<TicketDto> page = ticketService.getAgentTickets(1L, "GLOBAL", 0, 10, "OPEN", "COMP-ACME");
        assertThat(page.getItems()).anyMatch(t -> "COMP-ACME".equals(t.getCompanyId()));
    }

    @Test
    @DisplayName("Test 12: Audit trail records ticket lifecycle actions with timestamps")
    void testGetAudits_TracksActionsChronologically() {
        CreateTicketRequest req = CreateTicketRequest.builder()
                .subject("Audited ticket creation")
                .description("Checking that audit entry is created upon ticket registration.")
                .build();

        TicketDto created = ticketService.createTicket(req, 90L, "user90@hyrrapp.com", "User 90", "192.168.0.5");

        List<TicketAuditLogDto> audits = ticketService.getAudits(created.getPublicReference(), null);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).getAction()).isEqualTo("TICKET_CREATED");
        assertThat(audits.get(0).getOutcome()).isEqualTo("SUCCESS");
        assertThat(audits.get(0).getActorUserId()).isEqualTo(90L);
    }

    @Test
    @DisplayName("Tenant-scoped audit reads contain only events attached to that company")
    void testGetAudits_FiltersByVerifiedCompanyScope() {
        TicketDto companyTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Company ticket audit scope")
                        .description("Audit rows for this ticket belong to the ACME company tenant.")
                        .companyId("COMP-ACME")
                        .build(), 91L, "member@acme.example", "Member", "127.0.0.1");
        TicketDto personalTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Personal ticket audit scope")
                        .description("Audit rows for this personal ticket are not company visible.")
                        .build(), 92L, "user@example.invalid", "User", "127.0.0.1");

        List<TicketAuditLogDto> scopedAudits = ticketService.getAudits(null, null, "COMP-ACME");

        assertThat(scopedAudits).anyMatch(a -> companyTicket.getPublicReference().equals(a.getPublicReference()));
        assertThat(scopedAudits).noneMatch(a -> personalTicket.getPublicReference().equals(a.getPublicReference()));
    }

    @Test
    @DisplayName("Ticket audit pages are bounded, ordered, and restricted to the verified tenant")
    void testGetAuditsPage_IsBoundedAndTenantScoped() {
        TicketDto first = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("First tenant audit pagination ticket")
                        .description("Synthetic test record for paged audit history.")
                        .companyId("COMP-PAGE")
                        .build(), 201L, "first@example.test", "First", "127.0.0.1");
        TicketDto second = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Second tenant audit pagination ticket")
                        .description("Synthetic test record for paged audit history.")
                        .companyId("COMP-PAGE")
                        .build(), 202L, "second@example.test", "Second", "127.0.0.1");

        TicketPageResponse<TicketAuditLogDto> firstPage = ticketService.getAuditsPage(null, null, "COMP-PAGE", 0, 1);
        TicketPageResponse<TicketAuditLogDto> secondPage = ticketService.getAuditsPage(null, null, "COMP-PAGE", 1, 1);
        TicketPageResponse<TicketAuditLogDto> otherTenant = ticketService.getAuditsPage(null, null, "COMP-OTHER", 0, 1000);

        assertThat(firstPage.getItems()).hasSize(1);
        assertThat(firstPage.getSize()).isEqualTo(1);
        assertThat(firstPage.isHasNext()).isTrue();
        assertThat(secondPage.getItems()).hasSize(1);
        assertThat(secondPage.getItems().getFirst().getAuditId())
                .isNotEqualTo(firstPage.getItems().getFirst().getAuditId());
        assertThat(firstPage.getItems()).allMatch(a -> first.getPublicReference().equals(a.getPublicReference())
                || second.getPublicReference().equals(a.getPublicReference()));
        assertThat(otherTenant.getSize()).isEqualTo(100);
        assertThat(otherTenant.getItems()).isEmpty();
    }

    @Test
    @DisplayName("Requester and agent ticket pages use ticket ID as a stable creation-time tie-breaker")
    void ticketQueuePagesHaveDeterministicOrderingAndMaximumSize() {
        TicketDto olderId = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("First stable queue ticket")
                        .description("Synthetic record with a shared timestamp for queue ordering.")
                        .companyId("COMP-QUEUE")
                        .build(), 801L, "queue@example.test", "Queue User", "127.0.0.1");
        TicketDto newerId = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Second stable queue ticket")
                        .description("Synthetic record with a shared timestamp for queue ordering.")
                        .companyId("COMP-QUEUE")
                        .build(), 801L, "queue@example.test", "Queue User", "127.0.0.1");
        var sharedTimestamp = Instant.parse("2026-01-01T00:00:00Z");
        olderId.setCreatedAt(sharedTimestamp);
        newerId.setCreatedAt(sharedTimestamp);

        TicketPageResponse<TicketDto> requesterFirst = ticketService.getRequesterTickets(801L, 0, 1, null);
        TicketPageResponse<TicketDto> requesterSecond = ticketService.getRequesterTickets(801L, 1, 1, null);
        TicketPageResponse<TicketDto> agentFirst = ticketService.getAgentTickets(1L, "GLOBAL", 0, 1,
                null, "COMP-QUEUE");
        TicketPageResponse<TicketDto> oversized = ticketService.getRequesterTickets(801L, 0, 1000, null);

        assertThat(requesterFirst.getItems().getFirst().getId()).isEqualTo(newerId.getId());
        assertThat(requesterSecond.getItems().getFirst().getId()).isEqualTo(olderId.getId());
        assertThat(agentFirst.getItems().getFirst().getId()).isEqualTo(newerId.getId());
        assertThat(oversized.getSize()).isEqualTo(100);
    }

    @Test
    @DisplayName("Classification updates require update permission and the ticket company scope")
    void classificationUpdatesEnforcePermissionAndTenantScopeInService() {
        TicketDto companyTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Company-scoped classification security")
                        .description("Synthetic ticket used to verify service-level tenant enforcement.")
                        .companyId("COMP-CLASSIFY")
                        .build(), 401L, "requester@company.test", "Requester", "127.0.0.1");
        var update = com.hyrrapp.modules.support.ticket.priority.dto.UpdateTicketClassificationRequest.builder()
                .priority("HIGH").build();

        lenient().when(supportAuthorizationService.hasPermission(501L, "support.ticket.update")).thenReturn(true);
        lenient().when(supportTeamService.canUserAccessTeamScope(501L, "COMP-CLASSIFY")).thenReturn(false);
        assertThatThrownBy(() -> ticketService.updateTicketClassification(companyTicket.getPublicReference(),
                update, 501L, "agent@other-company.test", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(ticketService.findTicketByReference(companyTicket.getPublicReference()).orElseThrow().getPriority())
                .isEqualTo(companyTicket.getPriority());
        assertThat(ticketService.getAudits(companyTicket.getPublicReference(), null)).anyMatch(a ->
                "TICKET_CLASSIFICATION_UPDATE_DENIED".equals(a.getAction()) && "DENIED".equals(a.getOutcome()));

        TicketDto scopedTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Authorized company-scoped classification")
                        .description("Synthetic ticket used to verify an assigned support scope can update it.")
                        .companyId("COMP-ASSIGNED")
                        .build(), 402L, "another@company.test", "Requester", "127.0.0.1");
        lenient().when(supportAuthorizationService.hasPermission(502L, "support.ticket.update")).thenReturn(true);
        lenient().when(supportTeamService.canUserAccessTeamScope(502L, "COMP-ASSIGNED")).thenReturn(true);

        TicketDto updated = ticketService.updateTicketClassification(scopedTicket.getPublicReference(), update,
                502L, "assigned-agent@company.test", true, "127.0.0.1");
        assertThat(updated.getPriority()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("Status transitions require update permission and the ticket company scope")
    void statusTransitionsEnforcePermissionAndTenantScopeInService() {
        TicketDto companyTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Company-scoped transition authorization")
                        .description("Synthetic ticket used to verify service-level transition authorization.")
                        .companyId("COMP-TRANSITION")
                        .build(), 601L, "requester@company.test", "Requester", "127.0.0.1");
        var request = com.hyrrapp.modules.support.ticket.lifecycle.dto.TicketTransitionRequest.builder()
                .targetStatus("IN_PROGRESS").expectedCurrentStatus("OPEN").expectedVersion(0L).build();

        lenient().when(supportAuthorizationService.hasPermission(701L, "support.ticket.update")).thenReturn(true);
        lenient().when(supportTeamService.canUserAccessTeamScope(701L, "COMP-TRANSITION")).thenReturn(false);
        assertThatThrownBy(() -> ticketService.transitionTicketStatus(companyTicket.getPublicReference(), request,
                701L, "agent@other-company.test", true, "127.0.0.1"))
                .isInstanceOf(ResourceNotFoundException.class);
        TicketDto unchanged = ticketService.findTicketByReference(companyTicket.getPublicReference()).orElseThrow();
        assertThat(unchanged.getStatus()).isEqualTo("OPEN");
        assertThat(unchanged.getVersion()).isZero();
        assertThat(ticketService.getAudits(companyTicket.getPublicReference(), null)).anyMatch(a ->
                "TRANSITION_DENIED".equals(a.getAction()) && "DENIED".equals(a.getOutcome()));

        lenient().when(supportTeamService.canUserAccessTeamScope(702L, "COMP-TRANSITION")).thenReturn(true);
        lenient().when(supportAuthorizationService.hasPermission(702L, "support.ticket.update")).thenReturn(true);
        TicketDto allowedTicket = ticketService.createTicket(CreateTicketRequest.builder()
                        .subject("Authorized company transition")
                        .description("Synthetic ticket used to verify an assigned support scope can transition it.")
                        .companyId("COMP-TRANSITION")
                        .build(), 602L, "another@company.test", "Requester", "127.0.0.1");
        var allowed = ticketService.transitionTicketStatus(allowedTicket.getPublicReference(), request,
                702L, "assigned-agent@company.test", true, "127.0.0.1");
        assertThat(allowed.getNewStatus()).isEqualTo("IN_PROGRESS");
    }
}

