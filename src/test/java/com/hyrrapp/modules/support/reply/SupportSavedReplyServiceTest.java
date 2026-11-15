package com.hyrrapp.modules.support.reply;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.reply.dto.*;
import com.hyrrapp.modules.support.reply.placeholder.ContextualPlaceholderEngineImpl;
import com.hyrrapp.modules.support.reply.repository.SupportSavedReplyFavoriteRepository;
import com.hyrrapp.modules.support.reply.repository.SupportSavedReplyRepository;
import com.hyrrapp.modules.support.reply.service.SupportSavedReplyService;
import com.hyrrapp.modules.support.reply.service.impl.SupportSavedReplyServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@DisplayName("Module 39: Support Saved Reply Service Tests")
class SupportSavedReplyServiceTest {

    private SupportSavedReplyService service;
    private SupportTicketService ticketService;
    private SupportSavedReplyRepository replyRepository;
    private SupportSavedReplyFavoriteRepository favoriteRepository;

    @BeforeEach
    void setUp() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());

        ticketService = Mockito.mock(SupportTicketService.class);
        replyRepository = Mockito.mock(SupportSavedReplyRepository.class);
        favoriteRepository = Mockito.mock(SupportSavedReplyFavoriteRepository.class);

        SupportSavedReplyServiceImpl impl = new SupportSavedReplyServiceImpl(
                mapper,
                replyRepository,
                favoriteRepository,
                new ContextualPlaceholderEngineImpl(),
                ticketService
        );
        impl.init();
        this.service = impl;
    }

    @Test
    @DisplayName("Load seed templates and retrieve active templates by category")
    void testCatalogSeedInitializationAndListing() {
        SavedReplyPageResponse response = service.getSavedReplies(
                null, "GENERAL", null, null, 0, 20, 100L, true, "COMP-ACME"
        );

        assertNotNull(response);
        assertFalse(response.getItems().isEmpty(), "Seed templates should be loaded from catalog");
        assertTrue(response.getItems().stream().allMatch(t -> "ACTIVE".equals(t.getStatus())));
    }

    @Test
    @DisplayName("Create personal saved reply and verify scope isolation")
    void testCreatePersonalSavedReplyScopeIsolation() {
        CreateSavedReplyRequest request = CreateSavedReplyRequest.builder()
                .name("My Private Followup")
                .description("Followup for my assigned tickets")
                .category("GENERAL")
                .visibilityScope("PERSONAL")
                .communicationContext("CUSTOMER_REPLY")
                .body("Hi {{requester.firstName}}, just checking in on {{ticket.reference}}! - {{agent.firstName}}")
                .tags(List.of("followup", "personal"))
                .build();

        SupportSavedReplyDto created = service.createSavedReply(
                request, 101L, "agent1@example.com", "Agent One", true, "COMP-ACME"
        );

        assertNotNull(created);
        assertEquals("PERSONAL", created.getVisibilityScope());
        assertEquals(101L, created.getCreatorUserId());

        // Creator (User 101) can access it
        SupportSavedReplyDto accessible = service.getSavedReply(created.getTemplateId(), 101L, true, "COMP-ACME");
        assertNotNull(accessible);

        // Another user (User 202) must receive 404 Not Found (Anti-IDOR isolation)
        assertThrows(ResourceNotFoundException.class, () ->
                service.getSavedReply(created.getTemplateId(), 202L, true, "COMP-ACME")
        );
    }

    @Test
    @DisplayName("Non-support staff is denied from creating saved replies")
    void testNonSupportStaffDeniedCreation() {
        CreateSavedReplyRequest request = CreateSavedReplyRequest.builder()
                .name("Unauthorized Template")
                .category("GENERAL")
                .visibilityScope("COMPANY")
                .body("Hi {{requester.name}}")
                .build();

        assertThrows(AccessDeniedException.class, () ->
                service.createSavedReply(request, 999L, "customer@example.com", "Customer", false, "COMP-ACME")
        );
    }

    @Test
    @DisplayName("Preview resolves placeholders from authoritative ticket and agent without creating messages")
    void testPreviewResolvesTicketPlaceholders() {
        TicketDto mockTicket = TicketDto.builder()
                .publicReference("HIRR-7890")
                .subject("Billing discrepancy")
                .requesterName("Alice Cooper")
                .requesterEmail("alice@example.com")
                .companyId("COMP-ACME")
                .priority("HIGH")
                .build();

        when(ticketService.findTicketByReference(eq("HIRR-7890"))).thenReturn(Optional.of(mockTicket));

        UserPrincipal agentPrincipal = UserPrincipal.builder()
                .id(50L)
                .firstName("Sarah")
                .lastName("Connor")
                .email("sarah@hyrrapp.com")
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_SUPPORT_AGENT")))
                .build();

        CreateSavedReplyRequest req = CreateSavedReplyRequest.builder()
                .name("Billing Explainer")
                .category("BILLING")
                .visibilityScope("GLOBAL")
                .communicationContext("CUSTOMER_REPLY")
                .body("Dear {{requester.firstName}},\nRegarding case {{ticket.reference}} ({{ticket.subject}}).\nSincerely, {{agent.firstName}}")
                .build();

        SupportSavedReplyDto saved = service.createSavedReply(req, 50L, "sarah@hyrrapp.com", "Sarah", true, "GLOBAL");

        PreviewSavedReplyRequest previewReq = PreviewSavedReplyRequest.builder()
                .ticketReference("HIRR-7890")
                .targetContext("CUSTOMER_REPLY")
                .build();

        SavedReplyPreviewResponse preview = service.previewSavedReply(
                saved.getTemplateId(), previewReq, agentPrincipal, true, "COMP-ACME"
        );

        assertNotNull(preview);
        assertTrue(preview.isContextCompatible());
        assertTrue(preview.getRenderedBody().contains("Dear Alice,"));
        assertTrue(preview.getRenderedBody().contains("case HIRR-7890 (Billing discrepancy)."));
        assertTrue(preview.getRenderedBody().contains("Sincerely, Sarah"));
    }

    @Test
    @DisplayName("Context mismatch detected when previewing internal note template for customer reply")
    void testContextMismatchDetection() {
        CreateSavedReplyRequest req = CreateSavedReplyRequest.builder()
                .name("Internal Escalation Handoff")
                .category("TECHNICAL")
                .visibilityScope("GLOBAL")
                .communicationContext("INTERNAL_NOTE")
                .body("Internal note: ticket {{ticket.reference}} needs engineering review.")
                .build();

        SupportSavedReplyDto saved = service.createSavedReply(req, 10L, "lead@hyrrapp.com", "Team Lead", true, "GLOBAL");

        PreviewSavedReplyRequest previewReq = PreviewSavedReplyRequest.builder()
                .ticketReference(null)
                .targetContext("CUSTOMER_REPLY")
                .build();

        // Even with no ticket, contextCompatibility should be false because of context mismatch
        SavedReplyPreviewResponse preview = service.previewSavedReply(
                saved.getTemplateId(), previewReq, null, true, "GLOBAL"
        );

        assertNotNull(preview);
        assertFalse(preview.isContextCompatible(), "Internal note template should flag incompatible context for customer reply");
    }

    @Test
    @DisplayName("Toggle favorite is isolated to individual user")
    void testToggleFavoriteIsolatedToUser() {
        // TPL-HIRR-001 is a seed template
        SupportSavedReplyDto fav1 = service.toggleFavorite("TPL-HIRR-001", 100L);
        assertTrue(fav1.isFavorite());

        // Check listing for User 100
        SavedReplyPageResponse user100List = service.getSavedReplies(null, null, null, null, 0, 10, 100L, true, "GLOBAL");
        assertTrue(user100List.getItems().stream().anyMatch(t -> "TPL-HIRR-001".equals(t.getTemplateId()) && t.isFavorite()));

        // Check listing for User 200 (should NOT be favorite)
        SavedReplyPageResponse user200List = service.getSavedReplies(null, null, null, null, 0, 10, 200L, true, "GLOBAL");
        assertTrue(user200List.getItems().stream().anyMatch(t -> "TPL-HIRR-001".equals(t.getTemplateId()) && !t.isFavorite()));
    }

    @Test
    @DisplayName("Archive excludes template from normal listing and restore re-activates it")
    void testArchiveAndRestoreLifecycle() {
        CreateSavedReplyRequest req = CreateSavedReplyRequest.builder()
                .name("Temporary Campaign Template")
                .category("GENERAL")
                .visibilityScope("GLOBAL")
                .body("Hello {{requester.name}}")
                .build();

        SupportSavedReplyDto created = service.createSavedReply(req, 1L, "admin@hyrrapp.com", "Admin", true, "GLOBAL");

        // Archive
        SupportSavedReplyDto archived = service.archiveSavedReply(created.getTemplateId(), 1L, true, "GLOBAL");
        assertEquals("ARCHIVED", archived.getStatus());

        // Excluded from active listing
        SavedReplyPageResponse list = service.getSavedReplies(created.getName(), null, null, null, 0, 10, 1L, true, "GLOBAL");
        assertTrue(list.getItems().isEmpty(), "Archived templates should be filtered out of active listing");

        // Restore
        SupportSavedReplyDto restored = service.restoreSavedReply(created.getTemplateId(), 1L, true, "GLOBAL");
        assertEquals("ACTIVE", restored.getStatus());
    }

    @Test
    @DisplayName("Record template usage increments usage counter")
    void testRecordTemplateUsage() {
        SupportSavedReplyDto before = service.getSavedReply("TPL-HIRR-001", 1L, true, "GLOBAL");
        long initialCount = before.getUsageCount();

        service.recordTemplateUsage("TPL-HIRR-001");

        SupportSavedReplyDto after = service.getSavedReply("TPL-HIRR-001", 1L, true, "GLOBAL");
        assertEquals(initialCount + 1, (long) after.getUsageCount());
    }
}
