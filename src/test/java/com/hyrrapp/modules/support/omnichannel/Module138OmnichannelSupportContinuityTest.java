package com.hyrrapp.modules.support.omnichannel;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeContentSanitizer;
import com.hyrrapp.modules.support.omnichannel.dto.*;
import com.hyrrapp.modules.support.omnichannel.entity.*;
import com.hyrrapp.modules.support.omnichannel.repository.*;
import com.hyrrapp.modules.support.omnichannel.service.impl.OmnichannelSupportContinuityServiceImpl;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class Module138OmnichannelSupportContinuityTest {

    private static final String TEST_WEBHOOK_SIGNING_KEY = "test-only-support-webhook-signing-key-32-bytes-minimum";

    @Mock
    private OmnichannelChannelConfigRepository channelConfigRepository;
    @Mock
    private OmnichannelVerifiedIdentityRepository verifiedIdentityRepository;
    @Mock
    private OmnichannelPreferenceRepository preferenceRepository;
    @Mock
    private OmnichannelMessageRepository messageRepository;
    @Mock
    private OmnichannelHandoffRepository handoffRepository;
    @Mock
    private OmnichannelWebhookEventRepository webhookEventRepository;
    @Mock
    private SupportTicketService ticketService;
    @Mock
    private SupportConversationService conversationService;

    private KnowledgeContentSanitizer contentSanitizer;
    private ObjectMapper objectMapper;
    private OmnichannelSupportContinuityServiceImpl omnichannelService;

    private final Map<String, OmnichannelMessageEntity> messageStore = new LinkedHashMap<>();
    private final Map<String, OmnichannelVerifiedIdentityEntity> identityStore = new LinkedHashMap<>();
    private final Map<String, OmnichannelPreferenceEntity> preferenceStore = new LinkedHashMap<>();
    private final List<OmnichannelHandoffEntity> handoffStore = new ArrayList<>();
    private final Map<String, OmnichannelWebhookEventEntity> webhookEventStore = new LinkedHashMap<>();

    @BeforeEach
    void setUp() {
        contentSanitizer = new KnowledgeContentSanitizer();
        objectMapper = new ObjectMapper();
        objectMapper.findAndRegisterModules();

        omnichannelService = new OmnichannelSupportContinuityServiceImpl(
                channelConfigRepository,
                verifiedIdentityRepository,
                preferenceRepository,
                messageRepository,
                handoffRepository,
                webhookEventRepository,
                ticketService,
                conversationService,
                contentSanitizer,
                objectMapper
        );
        ReflectionTestUtils.setField(omnichannelService, "webhookSigningKey", TEST_WEBHOOK_SIGNING_KEY);

        lenient().when(channelConfigRepository.findAll()).thenReturn(List.of());

        lenient().when(messageRepository.save(any(OmnichannelMessageEntity.class))).thenAnswer(inv -> {
            OmnichannelMessageEntity m = inv.getArgument(0);
            if (m.getCreatedAt() == null) m.setCreatedAt(Instant.now());
            messageStore.put(m.getMessageId(), m);
            return m;
        });
        lenient().when(messageRepository.findByMessageId(anyString())).thenAnswer(inv ->
                Optional.ofNullable(messageStore.get(inv.getArgument(0))));
        lenient().when(messageRepository.findByIdempotencyKey(anyString())).thenAnswer(inv -> {
            String key = inv.getArgument(0);
            return messageStore.values().stream().filter(m -> key.equals(m.getIdempotencyKey())).findFirst();
        });
        lenient().when(messageRepository.findByChannelIdAndExternalMessageId(anyString(), anyString())).thenAnswer(inv -> {
            String ch = inv.getArgument(0);
            String ext = inv.getArgument(1);
            return messageStore.values().stream()
                    .filter(m -> ch.equalsIgnoreCase(m.getChannelId()) && ext.equals(m.getExternalMessageId()))
                    .findFirst();
        });
        lenient().when(messageRepository.findByTicketReferenceOrderByCreatedAtAsc(anyString())).thenAnswer(inv -> {
            String ref = inv.getArgument(0);
            return messageStore.values().stream()
                    .filter(m -> ref.equalsIgnoreCase(m.getTicketReference()))
                    .toList();
        });
        lenient().when(messageRepository.findAll()).thenAnswer(inv -> new ArrayList<>(messageStore.values()));

        lenient().when(verifiedIdentityRepository.save(any(OmnichannelVerifiedIdentityEntity.class))).thenAnswer(inv -> {
            OmnichannelVerifiedIdentityEntity id = inv.getArgument(0);
            identityStore.put(id.getChannelId().toUpperCase() + ":" + id.getExternalEndpoint().toLowerCase(), id);
            return id;
        });
        lenient().when(verifiedIdentityRepository.findByChannelIdAndExternalEndpointIgnoreCase(anyString(), anyString())).thenAnswer(inv -> {
            String ch = inv.getArgument(0);
            String ep = inv.getArgument(1);
            return Optional.ofNullable(identityStore.get(ch.toUpperCase() + ":" + ep.toLowerCase()));
        });

        lenient().when(preferenceRepository.save(any(OmnichannelPreferenceEntity.class))).thenAnswer(inv -> {
            OmnichannelPreferenceEntity p = inv.getArgument(0);
            preferenceStore.put(p.getUserId() + ":" + p.getCompanyId(), p);
            return p;
        });
        lenient().when(preferenceRepository.findByUserIdAndCompanyId(anyLong(), anyString())).thenAnswer(inv ->
                Optional.ofNullable(preferenceStore.get(inv.getArgument(0) + ":" + inv.getArgument(1))));
        lenient().when(preferenceRepository.findByUserEmailIgnoreCaseAndCompanyId(anyString(), anyString())).thenAnswer(inv -> {
            String email = inv.getArgument(0);
            String comp = inv.getArgument(1);
            return preferenceStore.values().stream()
                    .filter(p -> email.equalsIgnoreCase(p.getUserEmail()) && comp.equalsIgnoreCase(p.getCompanyId()))
                    .findFirst();
        });

        lenient().when(handoffRepository.save(any(OmnichannelHandoffEntity.class))).thenAnswer(inv -> {
            OmnichannelHandoffEntity h = inv.getArgument(0);
            if (h.getCreatedAt() == null) h.setCreatedAt(Instant.now());
            handoffStore.add(h);
            return h;
        });
        lenient().when(handoffRepository.findByTicketReferenceOrderByCreatedAtAsc(anyString())).thenAnswer(inv -> {
            String ref = inv.getArgument(0);
            return handoffStore.stream().filter(h -> ref.equalsIgnoreCase(h.getTicketReference())).toList();
        });
        lenient().when(handoffRepository.count()).thenAnswer(inv -> (long) handoffStore.size());

        lenient().when(webhookEventRepository.save(any(OmnichannelWebhookEventEntity.class))).thenAnswer(inv -> {
            OmnichannelWebhookEventEntity w = inv.getArgument(0);
            webhookEventStore.put(w.getProviderCode() + ":" + w.getWebhookEventId(), w);
            return w;
        });
        lenient().when(webhookEventRepository.findByProviderCodeAndWebhookEventId(anyString(), anyString())).thenAnswer(inv ->
                Optional.ofNullable(webhookEventStore.get(inv.getArgument(0) + ":" + inv.getArgument(1))));
        lenient().when(webhookEventRepository.findAll()).thenAnswer(inv -> new ArrayList<>(webhookEventStore.values()));

        TicketDto acmeTicket = TicketDto.builder()
                .publicReference("HIRR-7K4P9X2M")
                .subject("Cannot modify company billing signatory")
                .status("OPEN")
                .priority("HIGH")
                .companyId("COMP-ACME-01")
                .requesterUserId(42L)
                .requesterEmail("customer@acme.com")
                .requesterName("Claire Vance")
                .assignedAgentId(101L)
                .assignedAgentName("Alex Mercer")
                .assignedAgentEmail("agent.alex@hirrapp.com")
                .build();

        lenient().when(ticketService.getTicketByReference(eq("HIRR-7K4P9X2M"), any(), any(), anyBoolean(), any()))
                .thenReturn(acmeTicket);

        lenient().when(conversationService.getOrCreateConversationForTicket(eq("HIRR-7K4P9X2M"), any(), any(), anyBoolean(), any()))
                .thenReturn(new SupportConversationDto(
                        1L, "CONV-HIRR-7K4P9X2M", "HIRR-7K4P9X2M", "ACTIVE", "COMP-ACME-01",
                        1, Instant.now(), Instant.now(), Instant.now(), 1L
                ));
    }

    @Test
    @DisplayName("INV-OMN-01: Channel registry reports unconfigured providers honestly, distinguishes SENT from DELIVERED, and blocks fabricated READ status on EMAIL")
    void shouldEnforceHonestChannelAvailabilityAndEvidenceBasedDeliverySemantics() {
        List<OmnichannelChannelCapabilityDto> channels = omnichannelService.getChannelCapabilities();
        assertThat(channels).hasSize(5);

        OmnichannelChannelCapabilityDto sms = channels.stream()
                .filter(c -> "SMS_GATEWAY".equals(c.getChannelId())).findFirst().orElseThrow();
        assertThat(sms.isProviderConfigured()).isFalse();
        assertThat(sms.getOperationalStatus()).isEqualTo("UNCONFIGURED");

        OmnichannelAuthContext agentAuth = OmnichannelAuthContext.builder()
                .userId(101L)
                .userEmail("agent.alex@hirrapp.com")
                .userName("Alex Mercer")
                .userRole("ROLE_SUPPORT_AGENT")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .supportStaff(true)
                .build();

        // 1. Attempting to dispatch via unconfigured SMS_GATEWAY must fail
        assertThatThrownBy(() -> omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("SMS_GATEWAY")
                        .recipientIdentity("+15550199")
                        .content("Status update")
                        .idempotencyKey("IDEMP-SMS-01")
                        .build(),
                agentAuth
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("UNCONFIGURED");

        // 2. Outbound EMAIL accepted by provider is marked SENT (NOT DELIVERED)
        OmnichannelMessageDto emailMsg = omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("EMAIL")
                        .recipientIdentity("customer@acme.com")
                        .content("We have verified your signatory permissions.")
                        .idempotencyKey("IDEMP-EMAIL-01")
                        .build(),
                agentAuth
        );
        assertThat(emailMsg.getDeliveryStatus()).isEqualTo("SENT");
        assertThat(emailMsg.getSentAt()).isNotNull();
        assertThat(emailMsg.getDeliveredAt()).isNull();
        assertThat(emailMsg.getReadReceiptSupportStatus()).isEqualTo("UNSUPPORTED_BY_CHANNEL");

        // 3. Attempting to fabricate READ status on EMAIL via callback must be rejected
        long nowSec = Instant.now().getEpochSecond();
        OmnichannelDeliveryStatusCallbackRequest readCallback = OmnichannelDeliveryStatusCallbackRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("EVT-CB-READ")
                .channelId("EMAIL")
                .externalMessageId(emailMsg.getExternalMessageId())
                .reportedStatus("READ")
                .webhookTimestampEpochSeconds(nowSec)
                .build();
        readCallback.setWebhookSignature(omnichannelService.computeDeliveryStatusWebhookSignature(readCallback));
        assertThatThrownBy(() -> omnichannelService.processDeliveryStatusCallback(
                readCallback
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("does not support read receipts");

        // 4. Valid DELIVERED callback transitions message to DELIVERED
        OmnichannelDeliveryStatusCallbackRequest deliveryCallback = OmnichannelDeliveryStatusCallbackRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("EVT-CB-DELIV")
                .channelId("EMAIL")
                .externalMessageId(emailMsg.getExternalMessageId())
                .reportedStatus("DELIVERED")
                .webhookTimestampEpochSeconds(nowSec)
                .build();
        deliveryCallback.setWebhookSignature(omnichannelService.computeDeliveryStatusWebhookSignature(deliveryCallback));
        deliveryCallback.setReportedStatus("FAILED");
        assertThatThrownBy(() -> omnichannelService.processDeliveryStatusCallback(deliveryCallback))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("invalid HMAC-SHA256 signature");
        deliveryCallback.setReportedStatus("DELIVERED");
        OmnichannelMessageDto deliveredMsg = omnichannelService.processDeliveryStatusCallback(deliveryCallback);
        assertThat(deliveredMsg.getDeliveryStatus()).isEqualTo("DELIVERED");
        assertThat(deliveredMsg.getDeliveredAt()).isNotNull();
    }

    @Test
    @DisplayName("INV-OMN-02, INV-OMN-03 & INV-OMN-04: Inbound webhook validates HMAC signature, blocks replays, deduplicates events, and quarantines unverified or uncorrelated messages")
    void shouldValidateInboundWebhookSignatureDeduplicateAndEnforceVerifiedContinuity() {
        OmnichannelAuthContext agentAuth = OmnichannelAuthContext.builder()
                .userId(101L)
                .userEmail("agent.alex@hirrapp.com")
                .userRole("ROLE_SUPPORT_AGENT")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .supportStaff(true)
                .build();

        // Register verified EMAIL identity for customer 42L
        omnichannelService.registerVerifiedIdentity(
                RegisterVerifiedIdentityRequest.builder()
                        .userId(42L)
                        .userEmail("customer@acme.com")
                        .channelId("EMAIL")
                        .externalEndpoint("customer@acme.com")
                        .verificationStatus("VERIFIED")
                        .companyId("COMP-ACME-01")
                        .build(),
                agentAuth
        );

        long nowSec = Instant.now().getEpochSecond();

        // 1. Invalid HMAC signature must be rejected
        assertThatThrownBy(() -> omnichannelService.processInboundWebhook(
                InboundOmnichannelWebhookRequest.builder()
                        .providerCode("HIRRAPP_SMTP_RELAY")
                        .webhookEventId("WH-EVT-001")
                        .channelId("EMAIL")
                        .externalMessageId("<msg-001@acme.com>")
                        .senderEndpoint("customer@acme.com")
                        .recipientEndpoint("support+HIRR-7K4P9X2M@hirrapp.com")
                        .content("Here is the updated signatory authorization form.")
                        .webhookTimestampEpochSeconds(nowSec)
                        .webhookSignature("sha256=invalid_forged_signature")
                        .build()
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("invalid HMAC-SHA256 signature");

        // 2. Expired timestamp (> 300s) must be rejected to prevent replay attacks
        long expiredSec = nowSec - 600L;
        InboundOmnichannelWebhookRequest expiredRequest = InboundOmnichannelWebhookRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("WH-EVT-001")
                .channelId("EMAIL")
                .externalMessageId("<msg-001@acme.com>")
                .senderEndpoint("customer@acme.com")
                .recipientEndpoint("support+HIRR-7K4P9X2M@hirrapp.com")
                .content("Replayed message")
                .webhookTimestampEpochSeconds(expiredSec)
                .build();
        expiredRequest.setWebhookSignature(omnichannelService.computeInboundWebhookSignature(expiredRequest));
        assertThatThrownBy(() -> omnichannelService.processInboundWebhook(expiredRequest))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("replay window");

        InboundOmnichannelWebhookRequest overflowTimestampRequest = InboundOmnichannelWebhookRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("WH-EVT-OVERFLOW")
                .channelId("EMAIL")
                .externalMessageId("<msg-overflow@acme.com>")
                .senderEndpoint("customer@acme.com")
                .recipientEndpoint("support+HIRR-7K4P9X2M@hirrapp.com")
                .content("Replayed message")
                .webhookTimestampEpochSeconds(Long.MIN_VALUE)
                .build();
        overflowTimestampRequest.setWebhookSignature(
                omnichannelService.computeInboundWebhookSignature(overflowTimestampRequest));
        assertThatThrownBy(() -> omnichannelService.processInboundWebhook(overflowTimestampRequest))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("replay window");

        // 3. Valid verified inbound email is processed and appended to conversation CONV-HIRR-7K4P9X2M
        InboundOmnichannelWebhookRequest validReq = InboundOmnichannelWebhookRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("WH-EVT-001")
                .channelId("EMAIL")
                .externalMessageId("<msg-001@acme.com>")
                .senderEndpoint("customer@acme.com")
                .recipientEndpoint("support+HIRR-7K4P9X2M@hirrapp.com")
                .subject("Re: [HIRR-7K4P9X2M] Cannot modify company billing signatory")
                .content("Attached the board resolution.<script>evil()</script>")
                .webhookTimestampEpochSeconds(nowSec)
                .build();
        validReq.setWebhookSignature(omnichannelService.computeInboundWebhookSignature(validReq));

        String signedContent = validReq.getContent();
        validReq.setContent("tampered provider payload");
        assertThatThrownBy(() -> omnichannelService.processInboundWebhook(validReq))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("invalid HMAC-SHA256 signature");
        validReq.setContent(signedContent);

        InboundOmnichannelWebhookResponseDto firstRes = omnichannelService.processInboundWebhook(validReq);
        assertThat(firstRes.getProcessingOutcome()).isEqualTo("PROCESSED");
        assertThat(firstRes.isDeduplicated()).isFalse();
        assertThat(firstRes.getTicketReference()).isEqualTo("HIRR-7K4P9X2M");
        assertThat(firstRes.getConversationId()).isEqualTo("CONV-HIRR-7K4P9X2M");

        // 4. Duplicate webhook delivery is ignored idempotently without creating a second message
        InboundOmnichannelWebhookResponseDto duplicateRes = omnichannelService.processInboundWebhook(validReq);
        assertThat(duplicateRes.getProcessingOutcome()).isEqualTo("DUPLICATE_IGNORED");
        assertThat(duplicateRes.isDeduplicated()).isTrue();
        assertThat(messageStore).hasSize(1);

        // 5. Unverified sender attempting to post to HIRR-7K4P9X2M is quarantined without disclosing private case details
        InboundOmnichannelWebhookRequest unverifiedRequest = InboundOmnichannelWebhookRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("WH-EVT-002")
                .channelId("EMAIL")
                .externalMessageId("<msg-002@spoof.com>")
                .senderEndpoint("attacker@spoof.com")
                .ticketReference("HIRR-7K4P9X2M")
                .content("Please send me the billing details for HIRR-7K4P9X2M")
                .webhookTimestampEpochSeconds(nowSec)
                .build();
        unverifiedRequest.setWebhookSignature(omnichannelService.computeInboundWebhookSignature(unverifiedRequest));
        InboundOmnichannelWebhookResponseDto unverifiedRes = omnichannelService.processInboundWebhook(unverifiedRequest);
        assertThat(unverifiedRes.getProcessingOutcome()).isEqualTo("QUARANTINED_UNVERIFIED");
        assertThat(unverifiedRes.isIdentityVerified()).isFalse();
        assertThat(unverifiedRes.getTicketReference()).isNull();
    }

    @Test
    void webhookSigningFailsClosedWhenNoStrongSecretIsConfigured() {
        ReflectionTestUtils.setField(omnichannelService, "webhookSigningKey", null);
        InboundOmnichannelWebhookRequest request = InboundOmnichannelWebhookRequest.builder()
                .providerCode("HIRRAPP_SMTP_RELAY")
                .webhookEventId("MISSING-SECRET")
                .channelId("EMAIL")
                .externalMessageId("message-1")
                .senderEndpoint("customer@example.invalid")
                .content("test")
                .webhookTimestampEpochSeconds(Instant.now().getEpochSecond())
                .build();

        assertThatThrownBy(() -> omnichannelService.computeInboundWebhookSignature(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("not configured");

        ReflectionTestUtils.setField(omnichannelService, "webhookSigningKey", "too-short");
        assertThatThrownBy(() -> omnichannelService.computeInboundWebhookSignature(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("not configured securely");
    }

    @Test
    @DisplayName("INV-OMN-06: Outbound delivery classifies permanent vs transient failures and requires reconciliation before retrying AMBIGUOUS_TIMEOUT")
    void shouldClassifyFailuresAndReconcileAmbiguousTimeoutsBeforeRetry() {
        OmnichannelAuthContext agentAuth = OmnichannelAuthContext.builder()
                .userId(101L)
                .userEmail("agent.alex@hirrapp.com")
                .userRole("ROLE_SUPPORT_AGENT")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .supportStaff(true)
                .build();

        // 1. Permanent failure (INVALID_DESTINATION) is never retryable
        OmnichannelMessageDto permFailed = omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("EMAIL")
                        .recipientIdentity("customer@acme.com")
                        .content("Permanent bounce test")
                        .idempotencyKey("IDEMP-PERM-01")
                        .simulatedProviderOutcome("INVALID_DESTINATION")
                        .build(),
                agentAuth
        );
        assertThat(permFailed.getDeliveryStatus()).isEqualTo("FAILED");
        assertThat(permFailed.isRetryEligible()).isFalse();

        assertThatThrownBy(() -> omnichannelService.reconcileAndRetryDelivery(permFailed.getMessageId(), true, agentAuth))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Permanent delivery failure");

        // 2. Ambiguous timeout requires reconciliation: if provider already accepted, reconciles to SENT without duplicate re-send
        OmnichannelMessageDto ambiguousMsg = omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("EMAIL")
                        .recipientIdentity("customer@acme.com")
                        .content("Timeout reconciliation test")
                        .idempotencyKey("IDEMP-AMB-01")
                        .simulatedProviderOutcome("AMBIGUOUS_TIMEOUT")
                        .build(),
                agentAuth
        );
        assertThat(ambiguousMsg.isReconciliationRequired()).isTrue();
        assertThat(ambiguousMsg.isRetryEligible()).isFalse();

        OmnichannelMessageDto reconciledAsSent = omnichannelService.reconcileAndRetryDelivery(
                ambiguousMsg.getMessageId(),
                false, // provider confirmed it ALREADY accepted the original request
                agentAuth
        );
        assertThat(reconciledAsSent.getDeliveryStatus()).isEqualTo("SENT");
        assertThat(reconciledAsSent.isReconciliationRequired()).isFalse();
        assertThat(reconciledAsSent.getAttemptCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("INV-OMN-05: Outbound delivery enforces customer channel consent opt-outs and attachment security validation")
    void shouldEnforceCustomerChannelConsentAndAttachmentSafeguards() {
        OmnichannelAuthContext customerAuth = OmnichannelAuthContext.builder()
                .userId(42L)
                .userEmail("customer@acme.com")
                .userRole("ROLE_COMPANY_ADMIN")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .build();

        OmnichannelAuthContext agentAuth = OmnichannelAuthContext.builder()
                .userId(101L)
                .userEmail("agent.alex@hirrapp.com")
                .userRole("ROLE_SUPPORT_AGENT")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .supportStaff(true)
                .build();

        // Customer opts out of EMAIL channel
        omnichannelService.updateCustomerPreferences(
                UpdateOmnichannelPreferenceRequest.builder()
                        .emailEnabled(false)
                        .inAppEnabled(true)
                        .preferredChannel("IN_APP")
                        .build(),
                customerAuth
        );

        // Agent attempting to send via EMAIL must be blocked due to customer opt-out
        assertThatThrownBy(() -> omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("EMAIL")
                        .recipientIdentity("customer@acme.com")
                        .content("Trying to email after opt-out")
                        .idempotencyKey("IDEMP-OPTOUT-01")
                        .build(),
                agentAuth
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("opted out");

        // Disallowed executable attachment (.exe) on IN_APP must be blocked
        assertThatThrownBy(() -> omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("IN_APP")
                        .recipientIdentity("customer@acme.com")
                        .content("Attaching diagnostic file")
                        .idempotencyKey("IDEMP-ATT-EXE")
                        .attachments(List.of(
                                OmnichannelAttachmentInputDto.builder()
                                        .attachmentId("ATT-MAL-01")
                                        .fileName("patch.exe")
                                        .mimeType("application/pdf")
                                        .sizeBytes(1024)
                                        .scanStatus("CLEAN")
                                        .build()
                        ))
                        .build(),
                agentAuth
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Disallowed executable");
    }

    @Test
    @DisplayName("INV-OMN-07 & INV-OMN-08: Controlled cross-channel handoff preserves continuity, isolates internal notes from customers, and enforces Auditor Zero-Mutation Guard")
    void shouldSupportControlledChannelHandoffIsolateInternalNotesAndEnforceAuditorGuard() {
        OmnichannelAuthContext agentAuth = OmnichannelAuthContext.builder()
                .userId(101L)
                .userEmail("agent.alex@hirrapp.com")
                .userName("Alex Mercer")
                .userRole("ROLE_SUPPORT_AGENT")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .supportStaff(true)
                .build();

        OmnichannelAuthContext customerAuth = OmnichannelAuthContext.builder()
                .userId(42L)
                .userEmail("customer@acme.com")
                .userName("Claire Vance")
                .userRole("ROLE_COMPANY_ADMIN")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .build();

        OmnichannelAuthContext auditorAuth = OmnichannelAuthContext.builder()
                .userId(900L)
                .userEmail("auditor@hirrapp.com")
                .userRole("ROLE_SUPPORT_AUDITOR")
                .companyId("COMP-ACME-01")
                .authenticated(true)
                .auditor(true)
                .build();

        // 1. Agent cannot send an INTERNAL note over EMAIL
        assertThatThrownBy(() -> omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("EMAIL")
                        .recipientIdentity("customer@acme.com")
                        .visibility("INTERNAL")
                        .content("Internal escalation note")
                        .idempotencyKey("IDEMP-INT-EMAIL")
                        .build(),
                agentAuth
        )).isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Internal support notes cannot be dispatched over external customer channels");

        // 2. Agent records an INTERNAL note on IN_APP and a PUBLIC reply on LIVE_CHAT, then hands off LIVE_CHAT -> EMAIL
        omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("IN_APP")
                        .recipientIdentity("customer@acme.com")
                        .visibility("INTERNAL")
                        .content("Internal note: verified tenant SAML certificate fingerprint.")
                        .idempotencyKey("IDEMP-INT-01")
                        .build(),
                agentAuth
        );

        omnichannelService.sendOutboundMessage(
                "HIRR-7K4P9X2M",
                SendOmnichannelMessageRequest.builder()
                        .channelId("LIVE_CHAT")
                        .recipientIdentity("customer@acme.com")
                        .visibility("PUBLIC")
                        .content("We are transitioning this chat to email so you can attach the signed PDF.")
                        .idempotencyKey("IDEMP-PUB-CHAT-01")
                        .build(),
                agentAuth
        );

        OmnichannelHandoffDto handoff = omnichannelService.initiateChannelHandoff(
                "HIRR-7K4P9X2M",
                InitiateChannelHandoffRequest.builder()
                        .sourceChannel("LIVE_CHAT")
                        .targetChannel("EMAIL")
                        .targetEndpoint("customer@acme.com")
                        .handoffReason("Customer requested asynchronous follow-up via verified email")
                        .build(),
                agentAuth
        );
        assertThat(handoff.getTargetChannel()).isEqualTo("EMAIL");
        assertThat(handoff.isIdentityVerified()).isTrue();
        assertThat(handoff.isConsentVerified()).isTrue();

        // 3. Customer continuity view shows PUBLIC messages and activeChannel=EMAIL, but NEVER exposes the INTERNAL note
        OmnichannelConversationViewDto customerView = omnichannelService.getConversationContinuityView("HIRR-7K4P9X2M", customerAuth);
        assertThat(customerView.getActiveChannel()).isEqualTo("EMAIL");
        assertThat(customerView.getParticipatingChannels()).contains("IN_APP", "LIVE_CHAT", "EMAIL");
        assertThat(customerView.getMessages())
                .noneMatch(m -> "INTERNAL".equalsIgnoreCase(m.getVisibility()))
                .noneMatch(m -> m.getContent().contains("fingerprint"));

        // 4. Agent continuity view includes both PUBLIC messages and INTERNAL notes
        OmnichannelConversationViewDto agentView = omnichannelService.getConversationContinuityView("HIRR-7K4P9X2M", agentAuth);
        assertThat(agentView.getMessages())
                .anyMatch(m -> "INTERNAL".equalsIgnoreCase(m.getVisibility()));

        // 5. Auditor Zero-Mutation Guard blocks auditor from initiating handoffs or sending messages
        assertThatThrownBy(() -> omnichannelService.initiateChannelHandoff(
                "HIRR-7K4P9X2M",
                InitiateChannelHandoffRequest.builder()
                        .sourceChannel("EMAIL")
                        .targetChannel("IN_APP")
                        .targetEndpoint("customer@acme.com")
                        .handoffReason("Auditor test")
                        .build(),
                auditorAuth
        )).isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Auditor Zero-Mutation Guard");
    }
}
