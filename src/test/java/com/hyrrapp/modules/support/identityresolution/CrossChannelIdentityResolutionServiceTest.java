package com.hyrrapp.modules.support.identityresolution;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.chat.dto.ChatSessionDto;
import com.hyrrapp.modules.support.chat.dto.ChatSessionStatus;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import com.hyrrapp.modules.support.email.dto.EmailDeliveryRecordDto;
import com.hyrrapp.modules.support.email.service.SupportEmailChannelService;
import com.hyrrapp.modules.support.identityresolution.dto.*;
import com.hyrrapp.modules.support.identityresolution.service.impl.CrossChannelIdentityResolutionServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.dto.TicketPageResponse;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CrossChannelIdentityResolutionServiceTest {

    @Mock
    private SupportTicketService ticketService;

    @Mock
    private SupportChatService chatService;

    @Mock
    private SupportEmailChannelService emailChannelService;

    private CrossChannelIdentityResolutionServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new CrossChannelIdentityResolutionServiceImpl(ticketService, chatService, emailChannelService, null);
        service.init();
    }

    @Test
    @DisplayName("AC-01: Service initializes with seed identities from architecture catalog")
    void testInitializationWithSeeds() {
        List<ChannelIdentityDto> identities = service.getIdentitiesForCustomer(2L);
        assertNotNull(identities);
        assertFalse(identities.isEmpty());
        assertTrue(identities.stream().anyMatch(i -> i.getChannelType() == ChannelType.EMAIL));
        assertTrue(identities.stream().anyMatch(i -> i.getChannelType() == ChannelType.IN_APP));
    }

    @Test
    @DisplayName("AC-02: Link authenticated customer in-app channel identity auto-verifies")
    void testLinkInAppAutoVerified() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.IN_APP)
                .channelIdentifier("app-user-99")
                .setPrimary(false)
                .build();

        ChannelIdentityDto linked = service.linkIdentity(99L, req, 99L, "ROLE_USER");
        assertNotNull(linked);
        assertEquals(ChannelIdentityVerificationStatus.VERIFIED, linked.getVerificationStatus());
        assertEquals("PRIMARY_AUTHENTICATED_SESSION", linked.getVerificationMethod());
        assertNotNull(linked.getVerifiedAt());
    }

    @Test
    @DisplayName("AC-03: Link secondary unverified email sets PENDING_VERIFICATION")
    void testLinkSecondaryEmailPendingVerification() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("secondary.email@corp.com")
                .setPrimary(false)
                .build();

        ChannelIdentityDto linked = service.linkIdentity(2L, req, 2L, "ROLE_USER");
        assertNotNull(linked);
        assertEquals(ChannelIdentityVerificationStatus.PENDING_VERIFICATION, linked.getVerificationStatus());
        assertNull(linked.getVerifiedAt());
    }

    @Test
    @DisplayName("AC-04: Verify pending channel identity transitions to VERIFIED")
    void testVerifyPendingIdentity() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("verify.me@corp.com")
                .setPrimary(false)
                .build();

        ChannelIdentityDto linked = service.linkIdentity(2L, req, 2L, "ROLE_USER");
        assertEquals(ChannelIdentityVerificationStatus.PENDING_VERIFICATION, linked.getVerificationStatus());

        VerifyChannelIdentityRequest verifyReq = VerifyChannelIdentityRequest.builder()
                .verificationToken("PIN-789456")
                .build();

        ChannelIdentityDto verified = service.verifyIdentity(linked.getIdentityId(), verifyReq, 2L);
        assertEquals(ChannelIdentityVerificationStatus.VERIFIED, verified.getVerificationStatus());
        assertNotNull(verified.getVerifiedAt());
    }

    @Test
    @DisplayName("AC-05: False match protection - Conflicting identity detection triggers ConflictException and creates conflict record")
    void testConflictDetectionOnExistingVerifiedIdentifier() {
        // candidate@hirrapp.com is verified for customer 2L in seed data
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("candidate@hirrapp.com")
                .setPrimary(false)
                .build();

        // Customer 50 attempts to link customer 2's verified email
        assertThrows(IdentityConflictException.class, () -> {
            service.linkIdentity(50L, req, 50L, "ROLE_USER");
        });

        List<IdentityConflictDto> conflicts = service.getPendingConflicts();
        assertFalse(conflicts.isEmpty());
        assertTrue(conflicts.stream().anyMatch(c -> c.getChannelIdentifier().equalsIgnoreCase("candidate@hirrapp.com") &&
                                                   c.getClaimedCustomerId().equals(50L) &&
                                                   c.getExistingCustomerId().equals(2L)));
    }

    @Test
    @DisplayName("AC-06: Authorized staff resolves identity conflict with LINK_TO_CLAIMANT")
    void testResolveConflictLinkToClaimant() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("candidate@hirrapp.com")
                .setPrimary(false)
                .build();

        try {
            service.linkIdentity(60L, req, 60L, "ROLE_USER");
        } catch (IdentityConflictException ignored) {}

        List<IdentityConflictDto> conflicts = service.getPendingConflicts();
        IdentityConflictDto conflict = conflicts.stream()
                .filter(c -> c.getClaimedCustomerId().equals(60L))
                .findFirst()
                .orElseThrow();

        ResolveConflictRequest resolveReq = ResolveConflictRequest.builder()
                .action("LINK_TO_CLAIMANT")
                .resolutionNotes("Verified ownership through physical employee badge verification")
                .build();

        IdentityConflictDto resolved = service.resolveConflict(conflict.getConflictId(), resolveReq, 101L, "ROLE_SUPPORT_AGENT");
        assertEquals(IdentityConflictStatus.RESOLVED, resolved.getStatus());
        assertEquals("Verified ownership through physical employee badge verification", resolved.getResolutionNotes());
    }

    @Test
    @DisplayName("AC-07: Revoke channel identity marks status REVOKED")
    void testRevokeChannelIdentity() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("to.revoke@domain.com")
                .setPrimary(false)
                .build();

        ChannelIdentityDto linked = service.linkIdentity(2L, req, 2L, "ROLE_USER");
        ChannelIdentityDto revoked = service.revokeIdentity(linked.getIdentityId(), "User requested deletion", 2L, "ROLE_USER");

        assertEquals(ChannelIdentityVerificationStatus.REVOKED, revoked.getVerificationStatus());
        assertFalse(revoked.isPrimary());
    }

    @Test
    @DisplayName("AC-08: Auditor zero-mutation guard blocks linking, revoking, and conflict resolution")
    void testAuditorZeroMutationGuard() {
        LinkChannelIdentityRequest req = LinkChannelIdentityRequest.builder()
                .channelType(ChannelType.EMAIL)
                .channelIdentifier("auditor.test@domain.com")
                .build();

        assertThrows(AccessDeniedException.class, () -> {
            service.linkIdentity(2L, req, 505L, "ROLE_SUPPORT_QUALITY_AUDITOR");
        });

        assertThrows(AccessDeniedException.class, () -> {
            service.revokeIdentity("CHID-A101-EMAIL", "Auditor test", 505L, "ROLE_SUPPORT_QUALITY_AUDITOR");
        });

        ResolveConflictRequest resolveReq = ResolveConflictRequest.builder()
                .action("REJECT_CLAIM")
                .resolutionNotes("Auditor cannot resolve")
                .build();

        assertThrows(AccessDeniedException.class, () -> {
            service.resolveConflict("NON-EXISTENT", resolveReq, 505L, "ROLE_SUPPORT_QUALITY_AUDITOR");
        });
    }

    @Test
    @DisplayName("AC-09: Unified conversation continuity timeline aggregates in-app tickets, live chats, and email deliveries")
    void testContinuityTimelineAggregation() {
        // Mock ticket service
        TicketDto ticket = TicketDto.builder()
                .publicReference("HIRR-7K4P9X2M")
                .subject("Billing issue with invoice")
                .description("Customer billed twice for enterprise seat")
                .status("OPEN")
                .requesterUserId(2L)
                .requesterName("Jane Doe")
                .createdAt(Instant.now().minusSeconds(3600))
                .build();

        TicketPageResponse<TicketDto> ticketPage = TicketPageResponse.<TicketDto>builder()
                .items(List.of(ticket))
                .totalElements(1L)
                .totalPages(1)
                .page(0)
                .size(50)
                .build();

        when(ticketService.getRequesterTickets(eq(2L), anyInt(), anyInt(), anyString())).thenReturn(ticketPage);

        // Mock chat service
        ChatSessionDto chat = ChatSessionDto.builder()
                .sessionId("CHAT-9K2M4P7X")
                .customerId(2L)
                .customerName("Jane Doe")
                .subject("Need help with invoice deduction")
                .queueName("QUEUE-BILLING")
                .status(ChatSessionStatus.ACTIVE)
                .messageCount(5)
                .createdAt(Instant.now().minusSeconds(1800))
                .build();

        when(chatService.getCustomerSessions(2L)).thenReturn(List.of(chat));

        // Mock email channel service
        EmailDeliveryRecordDto email = EmailDeliveryRecordDto.builder()
                .id("DELV-1001")
                .ticketReference("HIRR-7K4P9X2M")
                .subject("Support update on invoice")
                .recipientEmail("candidate@hirrapp.com")
                .status("DELIVERED")
                .createdAt(Instant.now().minusSeconds(600))
                .build();

        when(emailChannelService.getDeliveriesForTicket("HIRR-7K4P9X2M")).thenReturn(List.of(email));

        CustomerContinuitySummaryDto summary = service.getContinuitySummary(2L);
        assertNotNull(summary);
        assertEquals(2L, summary.getCustomerId());
        assertEquals(1, summary.getActiveTicketsCount());
        assertEquals(1, summary.getActiveChatSessionsCount());

        List<UnifiedConversationTimelineItemDto> timeline = summary.getTimeline();
        assertNotNull(timeline);
        assertEquals(3, timeline.size());

        assertTrue(timeline.stream().anyMatch(i -> i.getItemType().equals("TICKET") && i.getChannel() == ChannelType.IN_APP));
        assertTrue(timeline.stream().anyMatch(i -> i.getItemType().equals("LIVE_CHAT_SESSION") && i.getChannel() == ChannelType.LIVE_CHAT));
        assertTrue(timeline.stream().anyMatch(i -> i.getItemType().equals("EMAIL_DELIVERY") && i.getChannel() == ChannelType.EMAIL));
    }

    @Test
    @DisplayName("AC-10: Associate ongoing interaction to existing ticket context")
    void testAssociateInteractionToTicket() {
        when(ticketService.findTicketByReference("HIRR-7K4P9X2M")).thenReturn(Optional.of(TicketDto.builder().publicReference("HIRR-7K4P9X2M").build()));

        AssociateInteractionRequest req = AssociateInteractionRequest.builder()
                .interactionType("LIVE_CHAT")
                .interactionReference("CHAT-9K2M4P7X")
                .targetTicketReference("HIRR-7K4P9X2M")
                .associationReason("Customer follow-up on existing billing inquiry")
                .build();

        assertDoesNotThrow(() -> {
            service.associateInteractionToTicket(req, 101L, "ROLE_SUPPORT_AGENT");
        });
    }

    @Test
    @DisplayName("AC-11: Lookup customer by verified channel identifier returns linked identities")
    void testLookupCustomerByChannelIdentifier() {
        CustomerIdentityLookupDto lookup = service.lookupCustomerByChannelIdentifier(ChannelType.EMAIL, "candidate@hirrapp.com");
        assertNotNull(lookup);
        assertEquals(2L, lookup.getCustomerId());
        assertEquals("candidate@hirrapp.com", lookup.getEmail());
        assertNotNull(lookup.getLinkedIdentities());
        assertFalse(lookup.getLinkedIdentities().isEmpty());
    }
}
