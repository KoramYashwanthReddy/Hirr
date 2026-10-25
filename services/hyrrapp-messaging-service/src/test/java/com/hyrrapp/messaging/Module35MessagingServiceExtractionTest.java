package com.hyrrapp.messaging;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import org.springframework.security.access.AccessDeniedException;
import com.hyrrapp.messaging.domain.ConversationType;
import com.hyrrapp.messaging.domain.InMailStatus;
import com.hyrrapp.messaging.domain.MessageType;
import com.hyrrapp.messaging.domain.ParticipantRole;
import com.hyrrapp.messaging.dto.*;
import com.hyrrapp.messaging.entity.*;
import com.hyrrapp.messaging.repository.*;
import com.hyrrapp.messaging.security.ConversationAuthorizationGuard;
import com.hyrrapp.messaging.security.MessagingJwtTokenProvider;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import com.hyrrapp.messaging.service.ConversationService;
import com.hyrrapp.messaging.service.InMailService;
import com.hyrrapp.messaging.service.MessageService;
import com.hyrrapp.messaging.service.RelationshipCheckClient;
import com.hyrrapp.messaging.websocket.MessagingWebSocketSessionRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = MessagingServiceApplication.class)
@ActiveProfiles("test")
public class Module35MessagingServiceExtractionTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @Autowired
    private ConversationService conversationService;

    @Autowired
    private MessageService messageService;

    @Autowired
    private InMailService inMailService;

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private ConversationParticipantRepository participantRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private InMailMessageRepository inMailMessageRepository;

    @Autowired
    private InMailQuotaRepository quotaRepository;

    @Autowired
    private MessagingOutboxEventRepository outboxEventRepository;

    @Autowired
    private ConversationAuthorizationGuard authorizationGuard;

    @Autowired
    private MessagingWebSocketSessionRegistry sessionRegistry;

    @Autowired
    private MessagingJwtTokenProvider tokenProvider;

    @Autowired
    private Environment environment;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private RelationshipCheckClient relationshipCheckClient;

    @TestConfiguration
    static class MockClientConfig {
        @Bean
        @Primary
        public RelationshipCheckClient relationshipCheckClient() {
            return Mockito.mock(RelationshipCheckClient.class);
        }
    }

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        // Default: users are not blocked
        when(relationshipCheckClient.isBlocked(anyLong(), anyLong())).thenReturn(false);
    }

    @Nested
    @DisplayName("1. Environment & Database Safety Verification")
    class DatabaseSafetyTests {

        @Test
        @DisplayName("Must never connect to PostgreSQL port 5432")
        void testNoPort5432Access() {
            String url = environment.getProperty("spring.datasource.url");
            assertThat(url)
                    .as("Must never point to port 5432")
                    .doesNotContain("5432");
            assertThat(url)
                    .as("Must use isolated test database")
                    .contains("h2:mem:");
        }
    }

    @Nested
    @DisplayName("2. Conversation Lifecycle & Membership Tests")
    class ConversationTests {

        @Test
        @DisplayName("Create 1:1 Direct Conversation and check participant roles")
        void testCreateDirectConversation() {
            MessagingPrincipal principal = MessagingPrincipal.of(101L, "user101@test.com", "CANDIDATE", null);

            CreateConversationRequest request = CreateConversationRequest.builder()
                    .title("Direct Chat")
                    .type(ConversationType.DIRECT)
                    .recipientId(102L)
                    .participantIds(List.of(102L))
                    .build();

            ConversationResponse response = conversationService.createConversation(principal, request);

            assertThat(response).isNotNull();
            assertThat(response.getId()).isNotNull();
            assertThat(response.getType()).isEqualTo(ConversationType.DIRECT);
            assertThat(response.getParticipants()).hasSize(2);

            // Verify membership guard
            assertThat(authorizationGuard.isParticipant(response.getId(), 101L)).isTrue();
            assertThat(authorizationGuard.isParticipant(response.getId(), 102L)).isTrue();
            assertThat(authorizationGuard.isParticipant(response.getId(), 999L)).isFalse();
        }

        @Test
        @DisplayName("Create Group Conversation with Admin and Member roles")
        void testCreateGroupConversation() {
            MessagingPrincipal principal = MessagingPrincipal.of(201L, "lead@test.com", "RECRUITER", 55L);

            CreateConversationRequest request = CreateConversationRequest.builder()
                    .title("Cloud Infrastructure Squad")
                    .type(ConversationType.GROUP)
                    .participantIds(List.of(202L, 203L, 204L))
                    .build();

            ConversationResponse response = conversationService.createConversation(principal, request);

            assertThat(response).isNotNull();
            assertThat(response.getType()).isEqualTo(ConversationType.GROUP);
            assertThat(response.getParticipants()).hasSize(4);

            // Creator is OWNER
            assertThat(response.getParticipants().stream()
                    .filter(p -> p.getUserId().equals(201L))
                    .findFirst().get().getRole()).isEqualTo(ParticipantRole.OWNER);
        }

        @Test
        @DisplayName("Reject conversation creation when participants are blocked")
        void testBlockedUserConversationRejection() {
            when(relationshipCheckClient.isBlocked(301L, 302L)).thenReturn(true);

            MessagingPrincipal principal = MessagingPrincipal.of(301L, "blocked_user@test.com", "CANDIDATE", null);
            CreateConversationRequest request = CreateConversationRequest.builder()
                    .title("Blocked Chat")
                    .type(ConversationType.DIRECT)
                    .recipientId(302L)
                    .participantIds(List.of(302L))
                    .build();

            assertThatThrownBy(() -> conversationService.createConversation(principal, request))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("block exists");
        }
    }

    @Nested
    @DisplayName("3. Messaging, Pagination & Read State Tests")
    class MessageHandlingTests {

        @Test
        @DisplayName("Send messages, verify unread counter increment and pagination")
        void testSendMessageAndUnreadCounters() {
            MessagingPrincipal sender = MessagingPrincipal.of(401L, "sender@test.com", "CANDIDATE", null);
            MessagingPrincipal recipient = MessagingPrincipal.of(402L, "recipient@test.com", "RECRUITER", 10L);

            ConversationResponse conv = conversationService.createConversation(sender, CreateConversationRequest.builder()
                    .title("Interview Followup")
                    .type(ConversationType.DIRECT)
                    .recipientId(402L)
                    .participantIds(List.of(402L))
                    .build());

            // Send message 1
            SendMessageRequest msg1 = SendMessageRequest.builder()
                    .content("Hello, sharing my portfolio.")
                    .type(MessageType.TEXT)
                    .build();
            MessageResponse sent1 = messageService.sendMessage(conv.getId(), sender, msg1);
            assertThat(sent1).isNotNull();
            assertThat(sent1.getContent()).isEqualTo("Hello, sharing my portfolio.");

            // Send message 2
            SendMessageRequest msg2 = SendMessageRequest.builder()
                    .content("Here is the updated architecture diagram.")
                    .type(MessageType.TEXT)
                    .build();
            MessageResponse sent2 = messageService.sendMessage(conv.getId(), sender, msg2);

            // Check unread count for recipient
            UnreadCountResponse unread = messageService.getUnreadCount(402L);
            assertThat(unread.getUnreadCount()).isGreaterThanOrEqualTo(2L);

            // Retrieve conversation messages with pagination
            PageResponse<MessageResponse> page = messageService.getConversationMessages(conv.getId(), 402L, PageRequest.of(0, 10));
            assertThat(page.getTotalElements()).isEqualTo(2);

            // Mark message 1 as read
            messageService.markMessageRead(conv.getId(), sent1.getId(), 402L);

            // Outbox event should exist for message sent
            List<MessagingOutboxEvent> events = outboxEventRepository.findAll();
            assertThat(events).isNotEmpty();
            assertThat(events.stream().anyMatch(e -> "MESSAGE_SENT".equals(e.getEventType()))).isTrue();
        }

        @Test
        @DisplayName("Soft delete message permissions: sender can delete, non-sender cannot")
        void testMessageDeletePermissions() {
            MessagingPrincipal sender = MessagingPrincipal.of(501L, "alice@test.com", "CANDIDATE", null);
            MessagingPrincipal other = MessagingPrincipal.of(502L, "bob@test.com", "CANDIDATE", null);

            ConversationResponse conv = conversationService.createConversation(sender, CreateConversationRequest.builder()
                    .title("Project Chat")
                    .type(ConversationType.DIRECT)
                    .recipientId(502L)
                    .participantIds(List.of(502L))
                    .build());

            MessageResponse sent = messageService.sendMessage(conv.getId(), sender, SendMessageRequest.builder()
                    .content("Typo message here")
                    .build());

            // Non-sender cannot delete
            assertThatThrownBy(() -> messageService.deleteMessage(conv.getId(), sent.getId(), other))
                    .isInstanceOf(AccessDeniedException.class)
                    .hasMessageContaining("message sender");

            // Sender can delete
            messageService.deleteMessage(conv.getId(), sent.getId(), sender);

            Message deleted = messageRepository.findById(sent.getId()).orElseThrow();
            assertThat(deleted.isDeleted()).isTrue();
            assertThat(deleted.getContent()).isEqualTo("[This message was deleted]");
        }
    }

    @Nested
    @DisplayName("4. InMail Quota, Response & Credit Refund Tests")
    class InMailBusinessRuleTests {

        @Test
        @DisplayName("Recruiter sends InMail, quota decrements, candidate response refunds credit on decline")
        void testInMailLifecycleAndCreditRefund() {
            Long recruiterId = 601L;
            Long candidateId = 602L;
            Long companyId = 88L;
            String cycle = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));

            // Seed quota: 2 total, 0 used
            quotaRepository.findByUserIdAndBillingCycleMonth(recruiterId, cycle).ifPresent(quotaRepository::delete);
            quotaRepository.save(InMailQuota.builder()
                    .userId(recruiterId)
                    .companyId(companyId)
                    .billingCycleMonth(cycle)
                    .totalAllowance(2)
                    .usedCount(0)
                    .refundedCount(0)
                    .build());

            MessagingPrincipal recruiter = MessagingPrincipal.of(recruiterId, "recruiter@hyrr.com", "RECRUITER", companyId);
            MessagingPrincipal candidate = MessagingPrincipal.of(candidateId, "candidate@hyrr.com", "CANDIDATE", null);

            // Send InMail 1
            SendInMailRequest req1 = SendInMailRequest.builder()
                    .recipientId(candidateId)
                    .subject("Principal Architect Opening")
                    .content("We saw your GitHub and would love to talk.")
                    .companyId(companyId)
                    .build();

            InMailResponse inMailResp = inMailService.sendInMail(recruiter, req1);
            assertThat(inMailResp).isNotNull();
            assertThat(inMailResp.getStatus()).isEqualTo(InMailStatus.PENDING);

            // Check quota: 1 used, 1 remaining
            InMailQuotaResponse quota1 = inMailService.getQuota(recruiterId, companyId);
            assertThat(quota1.getUsedCount()).isEqualTo(1);
            assertThat(quota1.getRemainingAllowance()).isEqualTo(1);

            // Candidate declines InMail -> credit refunded!
            InMailResponse response = inMailService.respondToInMail(inMailResp.getId(), candidate, RespondInMailRequest.builder()
                    .status(InMailStatus.DECLINED)
                    .responseNote("Thank you, not currently looking.")
                    .build());

            assertThat(response.getStatus()).isEqualTo(InMailStatus.DECLINED);
            assertThat(response.isCreditRefunded()).isTrue();

            // Check quota again: refundedCount should be 1, remaining allowance restored to 2
            InMailQuotaResponse quotaAfterRefund = inMailService.getQuota(recruiterId, companyId);
            assertThat(quotaAfterRefund.getRefundedCount()).isEqualTo(1);
            assertThat(quotaAfterRefund.getRemainingAllowance()).isEqualTo(2);

            // Verify INMAIL_RESPONDED outbox event
            assertThat(outboxEventRepository.findAll().stream()
                    .anyMatch(e -> "INMAIL_RESPONDED".equals(e.getEventType()))).isTrue();
        }

        @Test
        @DisplayName("InMail quota exhaustion throws BadRequestException")
        void testInMailQuotaExhaustion() {
            Long recruiterId = 701L;
            Long companyId = 99L;
            String cycle = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM"));

            // Seed exhausted quota: total 1, used 1
            quotaRepository.findByUserIdAndBillingCycleMonth(recruiterId, cycle).ifPresent(quotaRepository::delete);
            quotaRepository.save(InMailQuota.builder()
                    .userId(recruiterId)
                    .companyId(companyId)
                    .billingCycleMonth(cycle)
                    .totalAllowance(1)
                    .usedCount(1)
                    .refundedCount(0)
                    .build());

            MessagingPrincipal recruiter = MessagingPrincipal.of(recruiterId, "recruiter701@test.com", "RECRUITER", companyId);

            // Attempt to send should fail with quota exceeded
            assertThatThrownBy(() -> inMailService.sendInMail(recruiter, SendInMailRequest.builder()
                    .recipientId(703L)
                    .subject("Second Msg")
                    .content("Hi again!")
                    .companyId(companyId)
                    .build()))
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("InMail quota exceeded");
        }
    }

    @Nested
    @DisplayName("5. WebSocket Session Registry Tests")
    class WebSocketSessionRegistryTests {

        @Test
        @DisplayName("Register, lookup, and remove WebSocket sessions")
        void testSessionRegistry() {
            String sessionId = "ws-session-12345";
            String userIdentifier = "801";

            sessionRegistry.registerSession(userIdentifier, sessionId);
            assertThat(sessionRegistry.hasActiveSessions(userIdentifier)).isTrue();
            assertThat(sessionRegistry.getSessionsForUser(userIdentifier)).contains(sessionId);

            sessionRegistry.removeSession(userIdentifier, sessionId);
            assertThat(sessionRegistry.hasActiveSessions(userIdentifier)).isFalse();
            assertThat(sessionRegistry.getSessionsForUser(userIdentifier)).doesNotContain(sessionId);
        }
    }

    @Nested
    @DisplayName("6. End-to-End REST Controller API Tests")
    class RestApiEndpointTests {

        @Test
        @DisplayName("GET /api/v1/conversations returns 200 with JWT")
        void testGetConversationsEndpoint() throws Exception {
            String token = tokenProvider.generateToken(901L, "apiuser@test.com", "CANDIDATE", null);

            mockMvc.perform(get("/api/v1/conversations")
                            .header("Authorization", "Bearer " + token)
                            .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.content").isArray());
        }

        @Test
        @DisplayName("POST /api/v1/conversations creates conversation via REST")
        void testCreateConversationEndpoint() throws Exception {
            String token = tokenProvider.generateToken(902L, "creator@test.com", "CANDIDATE", null);

            CreateConversationRequest request = CreateConversationRequest.builder()
                    .title("Tech Lead Chat")
                    .type(ConversationType.DIRECT)
                    .recipientId(903L)
                    .participantIds(List.of(903L))
                    .build();

            mockMvc.perform(post("/api/v1/conversations")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data.id").isNotEmpty())
                    .andExpect(jsonPath("$.data.title").value("Tech Lead Chat"));
        }

        @Test
        @DisplayName("GET /api/v1/messages/unread-count returns 200 with JWT")
        void testGetUnreadCountEndpoint() throws Exception {
            String token = tokenProvider.generateToken(904L, "unreaduser@test.com", "CANDIDATE", null);

            mockMvc.perform(get("/api/v1/messages/unread-count")
                            .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.unreadCount").isNumber());
        }

        @Test
        @DisplayName("GET /internal/v1/messaging/unread-count with X-Internal-Service-Key")
        void testInternalUnreadCountEndpoint() throws Exception {
            String internalKey = environment.getProperty("hyrrapp.services.internal-service-key");
            mockMvc.perform(get("/internal/v1/messaging/unread-count?userId=905")
                            .header("X-Internal-Service-Key", internalKey)
                            .header("X-Caller-Service", "gateway"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.unreadCount").isNumber());
        }

        @Test
        @DisplayName("Reject requests with missing or invalid token")
        void testUnauthorizedAccess() throws Exception {
            mockMvc.perform(get("/api/v1/conversations"))
                    .andExpect(status().isUnauthorized());
        }
    }
}
