package com.hyrrapp.modules.support.omnichannel.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.knowledge.service.KnowledgeContentSanitizer;
import com.hyrrapp.modules.support.omnichannel.dto.*;
import com.hyrrapp.modules.support.omnichannel.entity.*;
import com.hyrrapp.modules.support.omnichannel.repository.*;
import com.hyrrapp.modules.support.omnichannel.service.OmnichannelSupportContinuityService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OmnichannelSupportContinuityServiceImpl implements OmnichannelSupportContinuityService {

    private final OmnichannelChannelConfigRepository channelConfigRepository;
    private final OmnichannelVerifiedIdentityRepository verifiedIdentityRepository;
    private final OmnichannelPreferenceRepository preferenceRepository;
    private final OmnichannelMessageRepository messageRepository;
    private final OmnichannelHandoffRepository handoffRepository;
    private final OmnichannelWebhookEventRepository webhookEventRepository;
    private final SupportTicketService ticketService;
    private final SupportConversationService conversationService;
    private final KnowledgeContentSanitizer contentSanitizer;
    private final ObjectMapper objectMapper;

    @Value("${hirrapp.support.omnichannel.webhook-signing-key:}")
    private String webhookSigningKey;

    private static final long MAX_WEBHOOK_REPLAY_WINDOW_SECONDS = 300L;
    private static final int MAX_INBOUND_CONTENT_LENGTH = 10000;

    private static final Set<String> PERMANENT_FAILURE_CATEGORIES = Set.of(
            "INVALID_DESTINATION",
            "PERMANENT_REJECTION",
            "INVALID_MESSAGE_CONTENT",
            "INVALID_CREDENTIALS"
    );

    private static final Set<String> TRANSIENT_FAILURE_CATEGORIES = Set.of(
            "TEMPORARY_PROVIDER_OUTAGE",
            "RATE_LIMIT",
            "RECIPIENT_UNAVAILABLE"
    );

    private static final Set<String> DISALLOWED_ATTACHMENT_EXTENSIONS = Set.of(
            ".exe", ".bat", ".cmd", ".sh", ".ps1", ".vbs", ".js", ".msi", ".dll", ".scr"
    );

    private static final Pattern REPLY_TO_TICKET_PATTERN = Pattern.compile(
            "(?:support\\+|hirr\\.)((?:TKT|HIRR|TICK)-[A-Z0-9-]+)",
            Pattern.CASE_INSENSITIVE
    );

    @Override
    @Transactional(readOnly = true)
    public OmnichannelCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/omnichannel-support-continuity-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                return objectMapper.readValue(is, OmnichannelCatalogDto.class);
            }
        } catch (Exception e) {
            log.error("Failed to load omnichannel-support-continuity-catalog.json", e);
            return OmnichannelCatalogDto.builder()
                    .system("HirrApp Ultimate Enterprise Support Platform")
                    .phase(138)
                    .module(Map.of("id", 138, "code", "MODULE-138", "title", "Omnichannel Support Communication & Conversation Continuity"))
                    .governance(Map.of())
                    .capabilities(List.of())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<OmnichannelChannelCapabilityDto> getChannelCapabilities() {
        List<OmnichannelChannelConfigEntity> configs = ensureDefaultChannelsLoaded();
        return configs.stream()
                .map(this::mapChannelConfigToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OmnichannelConversationViewDto getConversationContinuityView(
            String ticketReference,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to view support conversation continuity");
        }
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }

        String cleanRef = ticketReference.trim().toUpperCase(Locale.ROOT);
        TicketDto ticket = validateTicketAndTenantAccess(cleanRef, safeAuth);

        SupportConversationDto baseConv = conversationService.getOrCreateConversationForTicket(
                cleanRef,
                safeAuth.getUserId(),
                safeAuth.getUserEmail(),
                safeAuth.isSupportStaff() || safeAuth.isAuditor(),
                safeAuth.getCompanyId()
        );

        List<OmnichannelMessageEntity> persistedMessages = messageRepository.findByTicketReferenceOrderByCreatedAtAsc(cleanRef);
        Map<String, OmnichannelChannelConfigEntity> channelMap = ensureDefaultChannelsLoaded().stream()
                .collect(Collectors.toMap(OmnichannelChannelConfigEntity::getChannelId, c -> c, (a, b) -> a));

        List<OmnichannelMessageDto> unifiedMessages = new ArrayList<>();

        // Include baseline conversation messages if not already represented in omnichannel_messages
        Set<String> seenMessageIds = persistedMessages.stream()
                .map(OmnichannelMessageEntity::getMessageId)
                .collect(Collectors.toSet());

        try {
            SupportMessagePageResponse basePage = conversationService.getConversationMessages(
                    cleanRef, 0, 100, safeAuth.getUserId(), safeAuth.getUserEmail(),
                    safeAuth.isSupportStaff() || safeAuth.isAuditor(), safeAuth.getCompanyId());
            if (basePage != null && basePage.getMessages() != null) {
                for (SupportMessageDto bm : basePage.getMessages()) {
                    if (!seenMessageIds.contains(bm.getMessageId())) {
                        if (!safeAuth.isSupportStaff() && !safeAuth.isAuditor() && !"PUBLIC".equalsIgnoreCase(bm.getVisibility())) {
                            continue;
                        }
                        unifiedMessages.add(OmnichannelMessageDto.builder()
                                .messageId(bm.getMessageId())
                                .conversationId(baseConv.getConversationId())
                                .ticketReference(cleanRef)
                                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                                .channelId("IN_APP")
                                .direction("CUSTOMER".equalsIgnoreCase(bm.getSenderType()) ? "INBOUND" : "OUTBOUND")
                                .visibility(bm.getVisibility() != null ? bm.getVisibility() : "PUBLIC")
                                .senderUserId(bm.getSenderUserId())
                                .senderIdentity(bm.getSenderEmail())
                                .senderName(bm.getSenderName())
                                .senderRole(bm.getSenderRole())
                                .recipientIdentity("support@hirrapp.com")
                                .content(contentSanitizer.sanitizePlainText(bm.getContent()))
                                .contentType("TEXT_PLAIN")
                                .idempotencyKey("BASE-" + bm.getMessageId())
                                .correlationId("CORR-" + cleanRef)
                                .attachmentReferences(List.of())
                                .deliveryStatus("DELIVERED")
                                .readReceiptSupportStatus("SUPPORTED")
                                .attemptCount(1)
                                .maxAttempts(3)
                                .retryEligible(false)
                                .reconciliationRequired(false)
                                .deliveredAt(bm.getCreatedAt())
                                .createdAt(bm.getCreatedAt())
                                .build());
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Baseline conversation messages lookup skipped: {}", e.getMessage());
        }

        for (OmnichannelMessageEntity entity : persistedMessages) {
            // Strict Internal Note Confidentiality (INV-OMN-08): Never expose INTERNAL notes to customers
            if ("INTERNAL".equalsIgnoreCase(entity.getVisibility()) && !safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
                continue;
            }
            OmnichannelChannelConfigEntity chCfg = channelMap.get(entity.getChannelId());
            unifiedMessages.add(mapMessageEntityToDto(entity, chCfg, false));
        }

        unifiedMessages.sort(Comparator.comparing(
                (OmnichannelMessageDto m) -> m.getCreatedAt() != null ? m.getCreatedAt() : Instant.EPOCH
        ));

        List<OmnichannelHandoffDto> handoffs = handoffRepository.findByTicketReferenceOrderByCreatedAtAsc(cleanRef)
                .stream()
                .map(this::mapHandoffToDto)
                .collect(Collectors.toList());

        Set<String> participating = new LinkedHashSet<>();
        participating.add("IN_APP");
        unifiedMessages.forEach(m -> participating.add(m.getChannelId()));
        handoffs.forEach(h -> {
            participating.add(h.getSourceChannel());
            participating.add(h.getTargetChannel());
        });

        String activeChannel = !handoffs.isEmpty()
                ? handoffs.get(handoffs.size() - 1).getTargetChannel()
                : (!unifiedMessages.isEmpty() ? unifiedMessages.get(unifiedMessages.size() - 1).getChannelId() : "IN_APP");

        Instant lastActivity = !unifiedMessages.isEmpty()
                ? unifiedMessages.get(unifiedMessages.size() - 1).getCreatedAt()
                : baseConv.getLastMessageAt();

        return OmnichannelConversationViewDto.builder()
                .conversationId(baseConv.getConversationId())
                .ticketReference(cleanRef)
                .ticketStatus(ticket.getStatus())
                .ticketSubject(ticket.getSubject())
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .customerUserId(ticket.getRequesterUserId())
                .customerEmail(ticket.getRequesterEmail())
                .customerName(ticket.getRequesterName())
                .activeChannel(activeChannel)
                .participatingChannels(new ArrayList<>(participating))
                .assignedAgentId(ticket.getAssignedAgentId())
                .assignedAgentEmail(ticket.getAssignedAgentEmail() != null ? ticket.getAssignedAgentEmail() : ticket.getAssignedAgentName())
                .messages(unifiedMessages)
                .handoffHistory(handoffs)
                .availableChannels(getChannelCapabilities())
                .lastActivityAt(lastActivity)
                .build();
    }

    @Override
    @Transactional
    public OmnichannelMessageDto sendOutboundMessage(
            String ticketReference,
            SendOmnichannelMessageRequest request,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to send support messages");
        }
        if (request == null || request.getIdempotencyKey() == null || request.getIdempotencyKey().isBlank()) {
            throw new BadRequestException("Idempotency key is required to prevent duplicate outbound sends");
        }
        if (request.getChannelId() == null || request.getChannelId().isBlank()) {
            throw new BadRequestException("Target channel ID is required");
        }
        if (request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }

        String cleanRef = ticketReference.trim().toUpperCase(Locale.ROOT);
        String idempotencyKey = request.getIdempotencyKey().trim();

        // 1. Outbound idempotency check (INV-OMN-06)
        Optional<OmnichannelMessageEntity> existingOpt = messageRepository.findByIdempotencyKey(idempotencyKey);
        if (existingOpt.isPresent()) {
            OmnichannelMessageEntity existing = existingOpt.get();
            OmnichannelChannelConfigEntity cfg = getChannelConfigOrThrow(existing.getChannelId());
            return mapMessageEntityToDto(existing, cfg, true);
        }

        // 2. Verify conversation and tenant authorization
        TicketDto ticket = validateTicketAndTenantAccess(cleanRef, safeAuth);
        String channelId = request.getChannelId().trim().toUpperCase(Locale.ROOT);

        // 3. Verify channel is configured and operational (INV-OMN-01)
        OmnichannelChannelConfigEntity channelConfig = getChannelConfigOrThrow(channelId);
        if (!channelConfig.isProviderConfigured() || !"OPERATIONAL".equalsIgnoreCase(channelConfig.getOperationalStatus())) {
            throw new BadRequestException("Channel '" + channelId + "' is " + channelConfig.getOperationalStatus()
                    + " and its provider adapter is not configured for production delivery (INV-OMN-01)");
        }

        String cleanContent = contentSanitizer.sanitizePlainText(request.getContent().trim());
        if (cleanContent.length() > channelConfig.getMaxMessageLength()) {
            throw new BadRequestException("Message content exceeds maximum length of " + channelConfig.getMaxMessageLength() + " for channel " + channelId);
        }

        // 4. Internal note isolation guard (INV-OMN-08)
        String visibility = (request.getVisibility() != null && !request.getVisibility().isBlank())
                ? request.getVisibility().trim().toUpperCase(Locale.ROOT)
                : "PUBLIC";
        if ("INTERNAL".equals(visibility)) {
            if (!safeAuth.isSupportStaff()) {
                throw new AccessDeniedException("Only authorized support staff may create INTERNAL notes (INV-OMN-08)");
            }
            if (!"IN_APP".equals(channelId)) {
                throw new BadRequestException("Internal support notes cannot be dispatched over external customer channels (" + channelId + ") (INV-OMN-08)");
            }
        }

        // 5. Recipient validation & consent enforcement (INV-OMN-05)
        String recipient = request.getRecipientIdentity() != null ? request.getRecipientIdentity().trim() : "";
        if (safeAuth.isSupportStaff() && "PUBLIC".equals(visibility)) {
            // Prevent accidental sending to an unrelated customer recipient
            boolean matchesCustomerEmail = ticket.getRequesterEmail() != null
                    && ticket.getRequesterEmail().equalsIgnoreCase(recipient);
            boolean matchesVerifiedEndpoint = verifiedIdentityRepository
                    .findByChannelIdAndExternalEndpointIgnoreCase(channelId, recipient)
                    .map(id -> "VERIFIED".equalsIgnoreCase(id.getVerificationStatus())
                            && Objects.equals(id.getUserId(), ticket.getRequesterUserId()))
                    .orElse(false);

            if (!matchesCustomerEmail && !matchesVerifiedEndpoint) {
                throw new BadRequestException("Recipient '" + recipient + "' does not match the verified customer identity for ticket " + cleanRef + " (INV-OMN-02)");
            }

            // Enforce customer communication preferences & channel consent
            enforceCustomerChannelConsent(ticket.getRequesterUserId(), ticket.getRequesterEmail(),
                    ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL", channelId);
        }

        // 6. Validate attachments against channel restrictions and security scan status (INV-OMN-05)
        List<String> attachmentRefs = validateAndExtractAttachments(request.getAttachments(), channelConfig);

        SupportConversationDto conv = conversationService.getOrCreateConversationForTicket(
                cleanRef, safeAuth.getUserId(), safeAuth.getUserEmail(), safeAuth.isSupportStaff(), safeAuth.getCompanyId());

        // 7. Determine delivery evidence state (INV-OMN-01, INV-OMN-06)
        Instant now = Instant.now();
        String simulated = request.getSimulatedProviderOutcome() != null
                ? request.getSimulatedProviderOutcome().trim().toUpperCase(Locale.ROOT)
                : "DEFAULT";

        String deliveryStatus;
        String failureCategory = null;
        String failureReason = null;
        boolean retryEligible = false;
        boolean reconciliationRequired = false;
        Instant sentAt = null;
        Instant deliveredAt = null;
        Instant failedAt = null;
        String externalMsgId = "EXT-" + channelId + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);

        if (PERMANENT_FAILURE_CATEGORIES.contains(simulated)) {
            deliveryStatus = "FAILED";
            failureCategory = simulated;
            failureReason = "Provider rejected outbound submission permanently: " + simulated;
            retryEligible = false;
            failedAt = now;
        } else if (TRANSIENT_FAILURE_CATEGORIES.contains(simulated)) {
            deliveryStatus = "RETRY_PENDING";
            failureCategory = simulated;
            failureReason = "Transient provider error (" + simulated + "); scheduled for bounded backoff retry";
            retryEligible = true;
            failedAt = now;
        } else if ("AMBIGUOUS_TIMEOUT".equals(simulated)) {
            deliveryStatus = "RETRY_PENDING";
            failureCategory = "AMBIGUOUS_TIMEOUT";
            failureReason = "Provider socket timed out after request transmission; delivery state reconciliation required before retry (INV-OMN-06)";
            retryEligible = false;
            reconciliationRequired = true;
            failedAt = now;
        } else if ("IN_APP".equals(channelId)) {
            // In-app messages persisted directly to the HirrApp database are immediately DELIVERED
            deliveryStatus = "DELIVERED";
            sentAt = now;
            deliveredAt = now;
        } else {
            // External channels (EMAIL, LIVE_CHAT): Provider acceptance means SENT, NOT DELIVERED (INV-OMN-01)
            deliveryStatus = "SENT";
            sentAt = now;
        }

        String messageId = "OMSG-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT);
        String direction = safeAuth.isSupportStaff() ? "OUTBOUND" : "INBOUND";

        OmnichannelMessageEntity entity = OmnichannelMessageEntity.builder()
                .messageId(messageId)
                .conversationId(conv.getConversationId())
                .ticketReference(cleanRef)
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .channelId(channelId)
                .direction(direction)
                .visibility(visibility)
                .senderUserId(safeAuth.getUserId())
                .senderIdentity(safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "user@hirrapp.com")
                .senderName(safeAuth.getUserName())
                .senderRole(safeAuth.getUserRole())
                .recipientIdentity(recipient)
                .sanitizedContent(cleanContent)
                .contentType("TEXT_PLAIN")
                .externalMessageId(externalMsgId)
                .idempotencyKey(idempotencyKey)
                .replyToMessageId(request.getReplyToMessageId())
                .correlationId("CORR-" + cleanRef)
                .attachmentRefsCsv(String.join(",", attachmentRefs))
                .deliveryStatus(deliveryStatus)
                .failureCategory(failureCategory)
                .failureReason(failureReason)
                .attemptCount(1)
                .maxAttempts(channelConfig.getMaxRetryAttempts())
                .retryEligible(retryEligible)
                .reconciliationRequired(reconciliationRequired)
                .queuedAt(now)
                .sentAt(sentAt)
                .deliveredAt(deliveredAt)
                .failedAt(failedAt)
                .build();

        OmnichannelMessageEntity saved = messageRepository.save(entity);

        // Sync public customer/agent messages with SupportConversationService
        if ("PUBLIC".equals(visibility) && ("SENT".equals(deliveryStatus) || "DELIVERED".equals(deliveryStatus))) {
            try {
                CreateSupportMessageRequest convReq = new CreateSupportMessageRequest();
                convReq.setContent(cleanContent);
                conversationService.postMessage(
                        cleanRef,
                        convReq,
                        safeAuth.getUserId(),
                        safeAuth.getUserEmail(),
                        safeAuth.getUserName(),
                        safeAuth.getUserRole(),
                        safeAuth.isSupportStaff(),
                        safeAuth.getCompanyId()
                );
            } catch (Exception e) {
                log.debug("Non-fatal conversation sync note: {}", e.getMessage());
            }
        }

        return mapMessageEntityToDto(saved, channelConfig, false);
    }

    @Override
    @Transactional
    public InboundOmnichannelWebhookResponseDto processInboundWebhook(
            InboundOmnichannelWebhookRequest request
    ) {
        if (request == null) {
            throw new BadRequestException("Inbound webhook payload cannot be null");
        }
        if (request.getProviderCode() == null || request.getProviderCode().isBlank()
                || request.getWebhookEventId() == null || request.getWebhookEventId().isBlank()
                || request.getChannelId() == null || request.getChannelId().isBlank()
                || request.getExternalMessageId() == null || request.getExternalMessageId().isBlank()
                || request.getSenderEndpoint() == null || request.getSenderEndpoint().isBlank()) {
            throw new BadRequestException("Malformed webhook payload: providerCode, webhookEventId, channelId, externalMessageId, and senderEndpoint are required");
        }

        if (request.getContent() == null || request.getContent().isBlank()) {
            throw new BadRequestException("Inbound message content is required");
        }
        if (request.getContent().length() > MAX_INBOUND_CONTENT_LENGTH) {
            throw new BadRequestException("Inbound webhook payload exceeds maximum allowed content length of " + MAX_INBOUND_CONTENT_LENGTH + " characters (INV-OMN-04)");
        }

        String providerCode = request.getProviderCode().trim().toUpperCase(Locale.ROOT);
        String eventId = request.getWebhookEventId().trim();
        String channelId = request.getChannelId().trim().toUpperCase(Locale.ROOT);
        String externalMsgId = request.getExternalMessageId().trim();
        String senderEndpoint = request.getSenderEndpoint().trim();

        // 1. Verify timestamp replay window and HMAC-SHA256 webhook signature (INV-OMN-04)
        verifyWebhookAuthentication(inboundWebhookCanonicalFields(request),
                request.getWebhookTimestampEpochSeconds(), request.getWebhookSignature());

        // 2. Check webhook event idempotency & external message idempotency (INV-OMN-04)
        Optional<OmnichannelWebhookEventEntity> existingEvent =
                webhookEventRepository.findByProviderCodeAndWebhookEventId(providerCode, eventId);
        if (existingEvent.isPresent()) {
            return InboundOmnichannelWebhookResponseDto.builder()
                    .webhookEventId(eventId)
                    .processingOutcome("DUPLICATE_IGNORED")
                    .deduplicated(true)
                    .identityVerified(true)
                    .correlationId(existingEvent.get().getCorrelationId())
                    .statusNote("Duplicate provider webhook event ignored safely (INV-OMN-04)")
                    .build();
        }

        Optional<OmnichannelMessageEntity> existingMsg =
                messageRepository.findByChannelIdAndExternalMessageId(channelId, externalMsgId);
        if (existingMsg.isPresent()) {
            return InboundOmnichannelWebhookResponseDto.builder()
                    .webhookEventId(eventId)
                    .processingOutcome("DUPLICATE_IGNORED")
                    .deduplicated(true)
                    .identityVerified(true)
                    .ticketReference(existingMsg.get().getTicketReference())
                    .conversationId(existingMsg.get().getConversationId())
                    .messageId(existingMsg.get().getMessageId())
                    .correlationId(existingMsg.get().getCorrelationId())
                    .statusNote("Duplicate external message ID ignored safely (INV-OMN-04)")
                    .build();
        }

        OmnichannelChannelConfigEntity channelConfig = getChannelConfigOrThrow(channelId);
        List<String> attachmentRefs = validateAndExtractAttachments(request.getAttachments(), channelConfig);

        // 3. Resolve verified sender identity (INV-OMN-02)
        Optional<OmnichannelVerifiedIdentityEntity> verifiedOpt =
                verifiedIdentityRepository.findByChannelIdAndExternalEndpointIgnoreCase(channelId, senderEndpoint)
                        .filter(id -> "VERIFIED".equalsIgnoreCase(id.getVerificationStatus()));

        if (verifiedOpt.isEmpty()) {
            // Quarantine unverified sender without disclosing any private conversation or ticket existence (INV-OMN-02)
            OmnichannelWebhookEventEntity quarantined = OmnichannelWebhookEventEntity.builder()
                    .webhookEventId(eventId)
                    .providerCode(providerCode)
                    .channelId(channelId)
                    .eventType("INBOUND_MESSAGE")
                    .externalMessageId(externalMsgId)
                    .signatureVerified(true)
                    .processingOutcome("QUARANTINED_UNVERIFIED")
                    .correlationId("QUARANTINE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .build();
            webhookEventRepository.save(quarantined);

            return InboundOmnichannelWebhookResponseDto.builder()
                    .webhookEventId(eventId)
                    .processingOutcome("QUARANTINED_UNVERIFIED")
                    .deduplicated(false)
                    .identityVerified(false)
                    .correlationId(quarantined.getCorrelationId())
                    .statusNote("Sender endpoint is not verified; isolated for contact verification without accessing private support cases (INV-OMN-02)")
                    .build();
        }

        OmnichannelVerifiedIdentityEntity verifiedIdentity = verifiedOpt.get();

        // 4. Deterministic conversation correlation (never merge by subject/text similarity! INV-OMN-03)
        String resolvedTicketRef = resolveDeterministicTicketReference(request);
        if (resolvedTicketRef == null || resolvedTicketRef.isBlank()) {
            OmnichannelWebhookEventEntity quarantined = OmnichannelWebhookEventEntity.builder()
                    .webhookEventId(eventId)
                    .providerCode(providerCode)
                    .channelId(channelId)
                    .eventType("INBOUND_MESSAGE")
                    .externalMessageId(externalMsgId)
                    .signatureVerified(true)
                    .processingOutcome("QUARANTINED_UNVERIFIED")
                    .correlationId("UNCORRELATED-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                    .build();
            webhookEventRepository.save(quarantined);

            return InboundOmnichannelWebhookResponseDto.builder()
                    .webhookEventId(eventId)
                    .processingOutcome("QUARANTINED_UNVERIFIED")
                    .deduplicated(false)
                    .identityVerified(true)
                    .correlationId(quarantined.getCorrelationId())
                    .statusNote("No deterministic ticket or thread correlation token found; heuristic subject/text merging is prohibited (INV-OMN-03)")
                    .build();
        }

        // 5. Verify the correlated ticket belongs to the verified sender and tenant (INV-OMN-02)
        TicketDto ticket;
        try {
            ticket = ticketService.getTicketByReference(
                    resolvedTicketRef,
                    verifiedIdentity.getUserId(),
                    verifiedIdentity.getUserEmail(),
                    false,
                    "127.0.0.1"
            );
        } catch (Exception e) {
            throw new AccessDeniedException("Verified sender is not authorized to access or append to support case " + resolvedTicketRef + " (INV-OMN-02)");
        }

        if (!Objects.equals(ticket.getRequesterUserId(), verifiedIdentity.getUserId())
                && (ticket.getRequesterEmail() == null || !ticket.getRequesterEmail().equalsIgnoreCase(verifiedIdentity.getUserEmail()))) {
            throw new AccessDeniedException("Cross-user impersonation blocked: sender does not own ticket " + resolvedTicketRef + " (INV-OMN-02)");
        }

        if (ticket.getCompanyId() != null && verifiedIdentity.getCompanyId() != null
                && !"GLOBAL".equalsIgnoreCase(ticket.getCompanyId())
                && !ticket.getCompanyId().equalsIgnoreCase(verifiedIdentity.getCompanyId())) {
            throw new AccessDeniedException("Cross-tenant inbound message rejected for ticket " + resolvedTicketRef + " (INV-OMN-02)");
        }

        String cleanContent = contentSanitizer.sanitizePlainText(request.getContent().trim());
        String convId = "CONV-" + resolvedTicketRef;
        String messageId = "OMSG-IN-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT);
        Instant now = Instant.now();

        OmnichannelMessageEntity inboundMsg = OmnichannelMessageEntity.builder()
                .messageId(messageId)
                .conversationId(convId)
                .ticketReference(resolvedTicketRef)
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : verifiedIdentity.getCompanyId())
                .channelId(channelId)
                .direction("INBOUND")
                .visibility("PUBLIC")
                .senderUserId(verifiedIdentity.getUserId())
                .senderIdentity(senderEndpoint)
                .senderName(request.getSenderName() != null ? contentSanitizer.sanitizePlainText(request.getSenderName()) : verifiedIdentity.getUserEmail())
                .senderRole("ROLE_CUSTOMER")
                .recipientIdentity(request.getRecipientEndpoint() != null ? request.getRecipientEndpoint() : "support@hirrapp.com")
                .sanitizedContent(cleanContent)
                .contentType("TEXT_PLAIN")
                .externalMessageId(externalMsgId)
                .idempotencyKey("INB-" + providerCode + "-" + externalMsgId)
                .replyToMessageId(request.getInReplyToMessageId())
                .correlationId("CORR-" + resolvedTicketRef)
                .attachmentRefsCsv(String.join(",", attachmentRefs))
                .deliveryStatus("RECEIVED")
                .attemptCount(1)
                .maxAttempts(1)
                .retryEligible(false)
                .reconciliationRequired(false)
                .receivedAt(now)
                .deliveredAt(now)
                .build();

        messageRepository.save(inboundMsg);

        OmnichannelWebhookEventEntity webhookEvent = OmnichannelWebhookEventEntity.builder()
                .webhookEventId(eventId)
                .providerCode(providerCode)
                .channelId(channelId)
                .eventType("INBOUND_MESSAGE")
                .externalMessageId(externalMsgId)
                .signatureVerified(true)
                .processingOutcome("PROCESSED")
                .correlationId("CORR-" + resolvedTicketRef)
                .build();
        webhookEventRepository.save(webhookEvent);

        return InboundOmnichannelWebhookResponseDto.builder()
                .webhookEventId(eventId)
                .processingOutcome("PROCESSED")
                .deduplicated(false)
                .identityVerified(true)
                .ticketReference(resolvedTicketRef)
                .conversationId(convId)
                .messageId(messageId)
                .correlationId("CORR-" + resolvedTicketRef)
                .statusNote("Inbound message verified, normalized, and appended to conversation " + convId)
                .build();
    }

    @Override
    @Transactional
    public OmnichannelMessageDto processDeliveryStatusCallback(
            OmnichannelDeliveryStatusCallbackRequest request
    ) {
        if (request == null || request.getProviderCode() == null || request.getWebhookEventId() == null
                || request.getChannelId() == null || request.getReportedStatus() == null) {
            throw new BadRequestException("providerCode, webhookEventId, channelId, and reportedStatus are required");
        }

        String providerCode = request.getProviderCode().trim().toUpperCase(Locale.ROOT);
        String eventId = request.getWebhookEventId().trim();
        String channelId = request.getChannelId().trim().toUpperCase(Locale.ROOT);
        String targetLookupId = request.getExternalMessageId() != null ? request.getExternalMessageId() : request.getMessageId();

        verifyWebhookAuthentication(deliveryWebhookCanonicalFields(request),
                request.getWebhookTimestampEpochSeconds(), request.getWebhookSignature());

        OmnichannelMessageEntity message = (request.getMessageId() != null && !request.getMessageId().isBlank())
                ? messageRepository.findByMessageId(request.getMessageId().trim()).orElse(null)
                : null;
        if (message == null && request.getExternalMessageId() != null && !request.getExternalMessageId().isBlank()) {
            message = messageRepository.findByChannelIdAndExternalMessageId(channelId, request.getExternalMessageId().trim()).orElse(null);
        }
        if (message == null) {
            throw new ResourceNotFoundException("OmnichannelMessage", "identifier", String.valueOf(targetLookupId));
        }

        OmnichannelChannelConfigEntity channelConfig = getChannelConfigOrThrow(message.getChannelId());

        // Deduplicate repeated callback events
        if (webhookEventRepository.findByProviderCodeAndWebhookEventId(providerCode, eventId).isPresent()) {
            return mapMessageEntityToDto(message, channelConfig, true);
        }

        String newStatus = request.getReportedStatus().trim().toUpperCase(Locale.ROOT);

        // Enforce INV-OMN-01: Channels that do not support read receipts (such as EMAIL) must never record a fabricated READ status
        if ("READ".equals(newStatus) && !channelConfig.isSupportsReadReceipts()) {
            throw new BadRequestException("Channel '" + message.getChannelId()
                    + "' does not support read receipts; fabricating READ status is prohibited (INV-OMN-01)");
        }

        // Handle out-of-order status callbacks safely: never downgrade DELIVERED or READ back to SENT or QUEUED
        int currentRank = statusRank(message.getDeliveryStatus());
        int incomingRank = statusRank(newStatus);

        Instant now = Instant.now();
        if ("FAILED".equals(newStatus)) {
            if (!"DELIVERED".equalsIgnoreCase(message.getDeliveryStatus()) && !"READ".equalsIgnoreCase(message.getDeliveryStatus())) {
                String failCat = request.getFailureCategory() != null
                        ? request.getFailureCategory().trim().toUpperCase(Locale.ROOT)
                        : "TEMPORARY_PROVIDER_OUTAGE";
                boolean permanent = PERMANENT_FAILURE_CATEGORIES.contains(failCat);
                message.setDeliveryStatus(permanent ? "FAILED" : "RETRY_PENDING");
                message.setFailureCategory(failCat);
                message.setFailureReason(request.getFailureReason() != null ? request.getFailureReason() : "Delivery failure callback received");
                message.setRetryEligible(!permanent && message.getAttemptCount() < message.getMaxAttempts());
                message.setFailedAt(now);
            }
        } else if (incomingRank >= currentRank) {
            message.setDeliveryStatus(newStatus);
            message.setReconciliationRequired(false);
            message.setRetryEligible(false);
            if ("SENT".equals(newStatus) && message.getSentAt() == null) {
                message.setSentAt(now);
            } else if ("DELIVERED".equals(newStatus)) {
                if (message.getSentAt() == null) message.setSentAt(now);
                message.setDeliveredAt(now);
            } else if ("READ".equals(newStatus)) {
                if (message.getSentAt() == null) message.setSentAt(now);
                if (message.getDeliveredAt() == null) message.setDeliveredAt(now);
                message.setReadAt(now);
            }
        }

        OmnichannelMessageEntity saved = messageRepository.save(message);

        webhookEventRepository.save(OmnichannelWebhookEventEntity.builder()
                .webhookEventId(eventId)
                .providerCode(providerCode)
                .channelId(channelId)
                .eventType("DELIVERY_STATUS")
                .externalMessageId(message.getExternalMessageId())
                .signatureVerified(true)
                .processingOutcome("PROCESSED")
                .correlationId(message.getCorrelationId())
                .build());

        return mapMessageEntityToDto(saved, channelConfig, false);
    }

    @Override
    @Transactional
    public OmnichannelMessageDto reconcileAndRetryDelivery(
            String messageId,
            boolean providerConfirmedNotReceived,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isSupportStaff()) {
            throw new AccessDeniedException("Only authorized support staff may reconcile or retry failed message deliveries");
        }

        OmnichannelMessageEntity message = messageRepository.findByMessageId(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("OmnichannelMessage", "messageId", messageId));

        TicketDto ticket = validateTicketAndTenantAccess(message.getTicketReference(), safeAuth);
        OmnichannelChannelConfigEntity channelConfig = getChannelConfigOrThrow(message.getChannelId());

        // 1. Permanent failures must never be retried (INV-OMN-06)
        if (message.getFailureCategory() != null && PERMANENT_FAILURE_CATEGORIES.contains(message.getFailureCategory())) {
            throw new BadRequestException("Permanent delivery failure (" + message.getFailureCategory()
                    + ") is not eligible for retry (INV-OMN-06)");
        }

        // 2. Ambiguous timeout reconciliation (INV-OMN-06)
        if (message.isReconciliationRequired()) {
            if (!providerConfirmedNotReceived) {
                // Provider reconciliation showed the original request WAS accepted by the provider; mark SENT without re-sending!
                message.setReconciliationRequired(false);
                message.setRetryEligible(false);
                message.setDeliveryStatus("SENT");
                message.setFailureCategory(null);
                message.setFailureReason("Reconciled with provider: original submission was accepted; duplicate send prevented");
                if (message.getSentAt() == null) {
                    message.setSentAt(Instant.now());
                }
                return mapMessageEntityToDto(messageRepository.save(message), channelConfig, false);
            }
            // Provider confirmed it did NOT receive the timed-out request; allow safe retry
            message.setReconciliationRequired(false);
            message.setRetryEligible(true);
        }

        if (!message.isRetryEligible()) {
            throw new BadRequestException("Message " + messageId + " is not eligible for retry (status: " + message.getDeliveryStatus() + ")");
        }

        if (message.getAttemptCount() >= message.getMaxAttempts()) {
            message.setRetryEligible(false);
            message.setDeliveryStatus("FAILED");
            messageRepository.save(message);
            throw new BadRequestException("Retry attempts exhausted (" + message.getAttemptCount() + "/" + message.getMaxAttempts() + ") for message " + messageId + " (INV-OMN-06)");
        }

        // 3. Re-verify customer consent in case the user opted out while the message was pending retry (INV-OMN-05)
        enforceCustomerChannelConsent(ticket.getRequesterUserId(), ticket.getRequesterEmail(),
                ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL", message.getChannelId());

        Instant now = Instant.now();
        message.setAttemptCount(message.getAttemptCount() + 1);
        message.setDeliveryStatus("SENT");
        message.setFailureCategory(null);
        message.setFailureReason(null);
        message.setRetryEligible(false);
        message.setSentAt(now);

        OmnichannelMessageEntity saved = messageRepository.save(message);
        return mapMessageEntityToDto(saved, channelConfig, false);
    }

    @Override
    @Transactional
    public OmnichannelHandoffDto initiateChannelHandoff(
            String ticketReference,
            InitiateChannelHandoffRequest request,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isSupportStaff()) {
            throw new AccessDeniedException("Only authorized support agents may initiate a cross-channel conversation handoff");
        }
        if (request == null || request.getTargetChannel() == null || request.getTargetEndpoint() == null
                || request.getHandoffReason() == null || request.getHandoffReason().trim().length() < 5) {
            throw new BadRequestException("Source channel, target channel, target endpoint, and handoff reason are required");
        }

        String cleanRef = ticketReference.trim().toUpperCase(Locale.ROOT);
        TicketDto ticket = validateTicketAndTenantAccess(cleanRef, safeAuth);

        String sourceChannel = request.getSourceChannel() != null ? request.getSourceChannel().trim().toUpperCase(Locale.ROOT) : "IN_APP";
        String targetChannel = request.getTargetChannel().trim().toUpperCase(Locale.ROOT);
        String targetEndpoint = request.getTargetEndpoint().trim();

        // 1. Verify target channel is configured and operational (INV-OMN-01, INV-OMN-07)
        OmnichannelChannelConfigEntity targetConfig = getChannelConfigOrThrow(targetChannel);
        if (!targetConfig.isProviderConfigured() || !"OPERATIONAL".equalsIgnoreCase(targetConfig.getOperationalStatus())) {
            throw new BadRequestException("Cannot handoff conversation to unconfigured or unavailable channel '" + targetChannel + "' (INV-OMN-07)");
        }

        // 2. Verify target endpoint belongs to the ticket's customer and is VERIFIED (INV-OMN-02, INV-OMN-07)
        boolean verifiedCustomerEndpoint = false;
        if ("IN_APP".equals(targetChannel) || "EMAIL".equals(targetChannel)) {
            if (ticket.getRequesterEmail() != null && ticket.getRequesterEmail().equalsIgnoreCase(targetEndpoint)) {
                verifiedCustomerEndpoint = true;
            }
        }
        if (!verifiedCustomerEndpoint) {
            verifiedCustomerEndpoint = verifiedIdentityRepository
                    .findByChannelIdAndExternalEndpointIgnoreCase(targetChannel, targetEndpoint)
                    .map(id -> "VERIFIED".equalsIgnoreCase(id.getVerificationStatus())
                            && Objects.equals(id.getUserId(), ticket.getRequesterUserId()))
                    .orElse(false);
        }

        if (!verifiedCustomerEndpoint) {
            throw new BadRequestException("Handoff blocked: target endpoint '" + targetEndpoint
                    + "' on channel " + targetChannel + " is not a verified identity for customer " + ticket.getRequesterEmail() + " (INV-OMN-07)");
        }

        // 3. Verify customer communication consent for targetChannel (INV-OMN-05, INV-OMN-07)
        enforceCustomerChannelConsent(ticket.getRequesterUserId(), ticket.getRequesterEmail(),
                ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL", targetChannel);

        SupportConversationDto conv = conversationService.getOrCreateConversationForTicket(
                cleanRef, safeAuth.getUserId(), safeAuth.getUserEmail(), true, safeAuth.getCompanyId());

        OmnichannelHandoffEntity handoff = OmnichannelHandoffEntity.builder()
                .handoffId("HND-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase(Locale.ROOT))
                .conversationId(conv.getConversationId())
                .ticketReference(cleanRef)
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .sourceChannel(sourceChannel)
                .targetChannel(targetChannel)
                .targetEndpoint(targetEndpoint)
                .initiatedByUserId(safeAuth.getUserId() != null ? safeAuth.getUserId() : 100L)
                .initiatedByEmail(safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "agent@hirrapp.com")
                .assignedAgentId(request.getAssignedAgentId() != null ? request.getAssignedAgentId() : ticket.getAssignedAgentId())
                .assignedAgentEmail(request.getAssignedAgentEmail() != null ? request.getAssignedAgentEmail() : (ticket.getAssignedAgentEmail() != null ? ticket.getAssignedAgentEmail() : ticket.getAssignedAgentName()))
                .handoffReason(contentSanitizer.sanitizePlainText(request.getHandoffReason().trim()))
                .identityVerified(true)
                .consentVerified(true)
                .build();

        OmnichannelHandoffEntity saved = handoffRepository.save(handoff);
        return mapHandoffToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OmnichannelPreferenceDto getCustomerPreferences(Long targetUserId, OmnichannelAuthContext auth) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to view communication preferences");
        }
        Long resolvedUserId = targetUserId != null ? targetUserId : safeAuth.getUserId();
        if (!Objects.equals(resolvedUserId, safeAuth.getUserId()) && !safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
            throw new AccessDeniedException("You are not authorized to view another user's communication preferences");
        }
        String companyScope = safeAuth.getCompanyId() != null ? safeAuth.getCompanyId() : "GLOBAL";
        OmnichannelPreferenceEntity pref = preferenceRepository.findByUserIdAndCompanyId(resolvedUserId, companyScope)
                .orElseGet(() -> OmnichannelPreferenceEntity.builder()
                        .preferenceId("PREF-DEFAULT-" + resolvedUserId)
                        .userId(resolvedUserId)
                        .userEmail(safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "user@hirrapp.com")
                        .companyId(companyScope)
                        .inAppEnabled(true)
                        .emailEnabled(true)
                        .liveChatEnabled(true)
                        .smsEnabled(false)
                        .whatsappEnabled(false)
                        .promotionalOptIn(false)
                        .preferredChannel("IN_APP")
                        .consentEvidenceRef("ACCOUNT_TERMS_SERVICE_CONSENT")
                        .consentUpdatedAt(Instant.now())
                        .build());
        return mapPreferenceToDto(pref);
    }

    @Override
    @Transactional
    public OmnichannelPreferenceDto updateCustomerPreferences(
            UpdateOmnichannelPreferenceRequest request,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to update communication preferences");
        }
        Long resolvedUserId = (request != null && request.getTargetUserId() != null)
                ? request.getTargetUserId()
                : safeAuth.getUserId();

        if (!Objects.equals(resolvedUserId, safeAuth.getUserId()) && !safeAuth.isSupportStaff()) {
            throw new AccessDeniedException("You are not authorized to modify another user's communication preferences");
        }

        String companyScope = safeAuth.getCompanyId() != null ? safeAuth.getCompanyId() : "GLOBAL";
        String resolvedEmail = (request != null && request.getTargetUserEmail() != null && !request.getTargetUserEmail().isBlank())
                ? request.getTargetUserEmail().trim()
                : (safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "user@hirrapp.com");

        OmnichannelPreferenceEntity pref = preferenceRepository.findByUserIdAndCompanyId(resolvedUserId, companyScope)
                .orElseGet(() -> OmnichannelPreferenceEntity.builder()
                        .preferenceId("PREF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .userId(resolvedUserId)
                        .userEmail(resolvedEmail)
                        .companyId(companyScope)
                        .build());

        if (request != null) {
            if (request.getInAppEnabled() != null) pref.setInAppEnabled(request.getInAppEnabled());
            if (request.getEmailEnabled() != null) pref.setEmailEnabled(request.getEmailEnabled());
            if (request.getLiveChatEnabled() != null) pref.setLiveChatEnabled(request.getLiveChatEnabled());
            if (request.getSmsEnabled() != null) pref.setSmsEnabled(request.getSmsEnabled());
            if (request.getWhatsappEnabled() != null) pref.setWhatsappEnabled(request.getWhatsappEnabled());
            if (request.getPromotionalOptIn() != null) pref.setPromotionalOptIn(request.getPromotionalOptIn());
            if (request.getPreferredChannel() != null && !request.getPreferredChannel().isBlank()) {
                pref.setPreferredChannel(request.getPreferredChannel().trim().toUpperCase(Locale.ROOT));
            }
            if (request.getConsentEvidenceRef() != null && !request.getConsentEvidenceRef().isBlank()) {
                pref.setConsentEvidenceRef(request.getConsentEvidenceRef().trim());
            }
        }
        pref.setConsentUpdatedAt(Instant.now());
        pref.setUpdatedBy(safeAuth.getUserEmail() != null ? safeAuth.getUserEmail() : "USER");

        return mapPreferenceToDto(preferenceRepository.save(pref));
    }

    @Override
    @Transactional
    public OmnichannelVerifiedIdentityEntity registerVerifiedIdentity(
            RegisterVerifiedIdentityRequest request,
            OmnichannelAuthContext auth
    ) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        enforceNotAuditor(safeAuth);

        if (!safeAuth.isAuthenticated()) {
            throw new AccessDeniedException("Authentication is required to register a verified channel identity");
        }
        if (!Objects.equals(request.getUserId(), safeAuth.getUserId()) && !safeAuth.isSupportStaff()) {
            throw new AccessDeniedException("Cannot register a channel identity for another user principal");
        }

        String channelId = request.getChannelId().trim().toUpperCase(Locale.ROOT);
        String endpoint = request.getExternalEndpoint().trim();
        String companyId = request.getCompanyId() != null ? request.getCompanyId().trim()
                : (safeAuth.getCompanyId() != null ? safeAuth.getCompanyId() : "GLOBAL");

        OmnichannelVerifiedIdentityEntity entity = verifiedIdentityRepository
                .findByChannelIdAndExternalEndpointIgnoreCase(channelId, endpoint)
                .orElseGet(() -> OmnichannelVerifiedIdentityEntity.builder()
                        .identityId("OMNID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
                        .userId(request.getUserId())
                        .userEmail(request.getUserEmail().trim())
                        .companyId(companyId)
                        .channelId(channelId)
                        .externalEndpoint(endpoint)
                        .build());

        String status = request.getVerificationStatus() != null
                ? request.getVerificationStatus().trim().toUpperCase(Locale.ROOT)
                : "VERIFIED";
        entity.setVerificationStatus(status);
        entity.setVerificationMethod(request.getVerificationMethod() != null ? request.getVerificationMethod() : "AUTHENTICATED_OTP_VERIFICATION");
        if ("VERIFIED".equals(status)) {
            entity.setVerifiedAt(Instant.now());
        }

        return verifiedIdentityRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public OmnichannelOperationalMetricsDto getOperationalMetrics(OmnichannelAuthContext auth) {
        OmnichannelAuthContext safeAuth = normalizeAuth(auth);
        if (!safeAuth.isSupportStaff() && !safeAuth.isAuditor()) {
            throw new AccessDeniedException("Only support staff or auditors may view omnichannel operational metrics");
        }

        List<OmnichannelChannelConfigEntity> channels = ensureDefaultChannelsLoaded();
        long operationalCount = channels.stream().filter(c -> c.isProviderConfigured() && "OPERATIONAL".equalsIgnoreCase(c.getOperationalStatus())).count();
        long unconfiguredCount = channels.size() - operationalCount;

        List<OmnichannelMessageEntity> allMessages = messageRepository.findAll();
        long inboundCount = allMessages.stream().filter(m -> "INBOUND".equalsIgnoreCase(m.getDirection())).count();
        long outboundCount = allMessages.stream().filter(m -> "OUTBOUND".equalsIgnoreCase(m.getDirection())).count();
        long deliveredCount = allMessages.stream().filter(m -> "DELIVERED".equalsIgnoreCase(m.getDeliveryStatus()) || "READ".equalsIgnoreCase(m.getDeliveryStatus())).count();
        long failedCount = allMessages.stream().filter(m -> "FAILED".equalsIgnoreCase(m.getDeliveryStatus())).count();
        long retryPendingCount = allMessages.stream().filter(m -> "RETRY_PENDING".equalsIgnoreCase(m.getDeliveryStatus())).count();
        long reconCount = allMessages.stream().filter(OmnichannelMessageEntity::isReconciliationRequired).count();

        Map<String, Long> byChannel = allMessages.stream()
                .collect(Collectors.groupingBy(OmnichannelMessageEntity::getChannelId, Collectors.counting()));

        List<OmnichannelWebhookEventEntity> webhookEvents = webhookEventRepository.findAll();
        long dupWebhooks = webhookEvents.stream().filter(w -> "DUPLICATE_IGNORED".equalsIgnoreCase(w.getProcessingOutcome())).count();
        long quarantined = webhookEvents.stream().filter(w -> "QUARANTINED_UNVERIFIED".equalsIgnoreCase(w.getProcessingOutcome())).count();

        return OmnichannelOperationalMetricsDto.builder()
                .totalOperationalChannels(operationalCount)
                .totalUnconfiguredChannels(unconfiguredCount)
                .inboundMessagesProcessed(inboundCount)
                .outboundMessagesSubmitted(outboundCount)
                .deliveredMessagesCount(deliveredCount)
                .failedMessagesCount(failedCount)
                .retryPendingMessagesCount(retryPendingCount)
                .reconciliationRequiredCount(reconCount)
                .duplicateWebhooksRejected(dupWebhooks)
                .quarantinedUnverifiedInboundCount(quarantined)
                .totalChannelHandoffs(handoffRepository.count())
                .messagesByChannel(byChannel)
                .build();
    }

    @Override
    public String computeInboundWebhookSignature(InboundOmnichannelWebhookRequest request) {
        if (request == null) throw new IllegalArgumentException("Inbound webhook request is required");
        return computeWebhookHmac(inboundWebhookCanonicalFields(request));
    }

    @Override
    public String computeDeliveryStatusWebhookSignature(OmnichannelDeliveryStatusCallbackRequest request) {
        if (request == null) throw new IllegalArgumentException("Delivery status webhook request is required");
        return computeWebhookHmac(deliveryWebhookCanonicalFields(request));
    }

    private String computeWebhookHmac(List<String> fields) {
        byte[] key = requireWebhookSigningKey();
        try {
            StringBuilder canonical = new StringBuilder();
            for (String field : fields) {
                if (field == null) {
                    canonical.append("-1:");
                } else {
                    canonical.append(field.getBytes(StandardCharsets.UTF_8).length).append(':').append(field);
                }
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] raw = mac.doFinal(canonical.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder signature = new StringBuilder("sha256=");
            for (byte value : raw) signature.append(String.format("%02x", value));
            return signature.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 webhook signature", e);
        }
    }

    // =========================================================================
    // INTERNAL HELPERS & SECURITY GUARDS
    // =========================================================================

    private void verifyWebhookAuthentication(List<String> canonicalFields,
                                             Long timestampEpochSeconds,
                                             String providedSignature) {
        if (timestampEpochSeconds == null) {
            throw new AccessDeniedException("Webhook authentication failed: timestamp is required to prevent replay attacks (INV-OMN-04)");
        }
        long nowSeconds = Instant.now().getEpochSecond();
        if (timestampEpochSeconds < nowSeconds - MAX_WEBHOOK_REPLAY_WINDOW_SECONDS
                || timestampEpochSeconds > nowSeconds + MAX_WEBHOOK_REPLAY_WINDOW_SECONDS) {
            throw new AccessDeniedException("Webhook authentication failed: timestamp outside allowed 300-second replay window (INV-OMN-04)");
        }
        if (providedSignature == null || providedSignature.isBlank()) {
            throw new AccessDeniedException("Webhook authentication failed: missing cryptographic HMAC signature (INV-OMN-04)");
        }
        String expected = computeWebhookHmac(canonicalFields);
        if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), providedSignature.trim().getBytes(StandardCharsets.UTF_8))) {
            throw new AccessDeniedException("Webhook authentication failed: invalid HMAC-SHA256 signature (INV-OMN-04)");
        }
    }

    private byte[] requireWebhookSigningKey() {
        if (webhookSigningKey == null || webhookSigningKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Support webhook verification is not configured");
        }
        byte[] key = webhookSigningKey.getBytes(StandardCharsets.UTF_8);
        if (key.length < 32) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Support webhook verification is not configured securely");
        }
        return key;
    }

    private List<String> inboundWebhookCanonicalFields(InboundOmnichannelWebhookRequest request) {
        List<String> fields = new ArrayList<>(List.of("support-inbound-webhook-v1"));
        fields.add(request.getProviderCode());
        fields.add(request.getWebhookEventId());
        fields.add(request.getChannelId());
        fields.add(request.getExternalMessageId());
        fields.add(request.getSenderEndpoint());
        fields.add(request.getSenderName());
        fields.add(request.getRecipientEndpoint());
        fields.add(request.getSubject());
        fields.add(request.getContent());
        fields.add(request.getTicketReference());
        fields.add(request.getInReplyToMessageId());
        fields.add(request.getCompanyId());
        fields.add(request.getWebhookTimestampEpochSeconds() != null
                ? request.getWebhookTimestampEpochSeconds().toString() : null);
        List<OmnichannelAttachmentInputDto> attachments = request.getAttachments();
        fields.add(attachments == null ? null : Integer.toString(attachments.size()));
        if (attachments != null) {
            for (OmnichannelAttachmentInputDto attachment : attachments) {
                fields.add(attachment == null ? null : attachment.getAttachmentId());
                fields.add(attachment == null ? null : attachment.getFileName());
                fields.add(attachment == null ? null : attachment.getMimeType());
                fields.add(attachment == null ? null : Long.toString(attachment.getSizeBytes()));
                fields.add(attachment == null ? null : attachment.getScanStatus());
            }
        }
        return fields;
    }

    private List<String> deliveryWebhookCanonicalFields(OmnichannelDeliveryStatusCallbackRequest request) {
        return Arrays.asList(
                "support-delivery-webhook-v1",
                request.getProviderCode(),
                request.getWebhookEventId(),
                request.getChannelId(),
                request.getMessageId(),
                request.getExternalMessageId(),
                request.getReportedStatus(),
                request.getFailureCategory(),
                request.getFailureReason(),
                request.getWebhookTimestampEpochSeconds() != null
                        ? request.getWebhookTimestampEpochSeconds().toString() : null
        );
    }

    private String resolveDeterministicTicketReference(InboundOmnichannelWebhookRequest request) {
        if (request.getTicketReference() != null && !request.getTicketReference().isBlank()) {
            return request.getTicketReference().trim().toUpperCase(Locale.ROOT);
        }
        if (request.getRecipientEndpoint() != null) {
            Matcher m = REPLY_TO_TICKET_PATTERN.matcher(request.getRecipientEndpoint());
            if (m.find()) {
                return m.group(1).toUpperCase(Locale.ROOT);
            }
        }
        if (request.getInReplyToMessageId() != null) {
            Matcher m = REPLY_TO_TICKET_PATTERN.matcher(request.getInReplyToMessageId());
            if (m.find()) {
                return m.group(1).toUpperCase(Locale.ROOT);
            }
        }
        return null;
    }

    private TicketDto validateTicketAndTenantAccess(String ticketReference, OmnichannelAuthContext auth) {
        boolean isSupportOrAuditor = auth.isSupportStaff() || auth.isAuditor();
        TicketDto ticket = ticketService.getTicketByReference(
                ticketReference,
                auth.getUserId(),
                auth.getUserEmail(),
                isSupportOrAuditor,
                "127.0.0.1"
        );
        if (ticket == null) {
            throw new ResourceNotFoundException("SupportTicket", "ticketReference", ticketReference);
        }

        // Enforce strict tenant isolation
        if (ticket.getCompanyId() != null && !ticket.getCompanyId().isBlank()
                && !"GLOBAL".equalsIgnoreCase(ticket.getCompanyId())
                && auth.getCompanyId() != null && !auth.getCompanyId().isBlank()
                && !"GLOBAL".equalsIgnoreCase(auth.getCompanyId())) {
            if (!ticket.getCompanyId().equalsIgnoreCase(auth.getCompanyId())) {
                throw new AccessDeniedException("Cross-company access to conversation for ticket " + ticketReference + " is denied (INV-OMN-02)");
            }
        }

        // Enforce customer ownership if caller is not support staff or auditor
        if (!auth.isSupportStaff() && !auth.isAuditor()) {
            boolean ownsById = ticket.getRequesterUserId() != null && Objects.equals(ticket.getRequesterUserId(), auth.getUserId());
            boolean ownsByEmail = ticket.getRequesterEmail() != null && auth.getUserEmail() != null
                    && ticket.getRequesterEmail().equalsIgnoreCase(auth.getUserEmail());
            if (!ownsById && !ownsByEmail) {
                throw new AccessDeniedException("You are not authorized to access conversation for ticket " + ticketReference + " (INV-OMN-02)");
            }
        }

        return ticket;
    }

    private void enforceCustomerChannelConsent(Long customerUserId, String customerEmail, String companyId, String channelId) {
        if ("IN_APP".equalsIgnoreCase(channelId)) {
            return; // Authenticated in-app case portal is always available for active support tickets
        }
        String scope = (companyId != null && !companyId.isBlank()) ? companyId : "GLOBAL";
        Optional<OmnichannelPreferenceEntity> prefOpt = Optional.empty();
        if (customerUserId != null) {
            prefOpt = preferenceRepository.findByUserIdAndCompanyId(customerUserId, scope);
        }
        if (prefOpt.isEmpty() && customerEmail != null) {
            prefOpt = preferenceRepository.findByUserEmailIgnoreCaseAndCompanyId(customerEmail, scope);
        }

        if (prefOpt.isPresent()) {
            OmnichannelPreferenceEntity pref = prefOpt.get();
            boolean allowed = switch (channelId.toUpperCase(Locale.ROOT)) {
                case "EMAIL" -> pref.isEmailEnabled();
                case "LIVE_CHAT" -> pref.isLiveChatEnabled();
                case "SMS_GATEWAY" -> pref.isSmsEnabled();
                case "WHATSAPP_BUSINESS" -> pref.isWhatsappEnabled();
                default -> false;
            };
            if (!allowed) {
                throw new BadRequestException("Outbound delivery blocked: customer has opted out or revoked consent for channel " + channelId + " (INV-OMN-05)");
            }
        }
    }

    private List<String> validateAndExtractAttachments(
            List<OmnichannelAttachmentInputDto> attachments,
            OmnichannelChannelConfigEntity channelConfig
    ) {
        if (attachments == null || attachments.isEmpty()) {
            return List.of();
        }
        if (!channelConfig.isSupportsAttachments()) {
            throw new BadRequestException("Channel " + channelConfig.getChannelId() + " does not support file attachments (INV-OMN-05)");
        }

        Set<String> allowedMimes = Arrays.stream(
                        (channelConfig.getAllowedMimeTypesCsv() != null ? channelConfig.getAllowedMimeTypesCsv() : "").split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        List<String> refs = new ArrayList<>();
        for (OmnichannelAttachmentInputDto att : attachments) {
            if (att == null) continue;
            String fileName = att.getFileName() != null ? att.getFileName().trim() : "attachment";
            String lowerName = fileName.toLowerCase(Locale.ROOT);
            for (String blockedExt : DISALLOWED_ATTACHMENT_EXTENSIONS) {
                if (lowerName.endsWith(blockedExt)) {
                    throw new BadRequestException("Disallowed executable or script attachment format rejected: " + fileName + " (INV-OMN-05)");
                }
            }
            if (att.getSizeBytes() <= 0 || att.getSizeBytes() > channelConfig.getMaxAttachmentSizeBytes()) {
                throw new BadRequestException("Attachment '" + fileName + "' exceeds maximum allowed size of "
                        + channelConfig.getMaxAttachmentSizeBytes() + " bytes for channel " + channelConfig.getChannelId() + " (INV-OMN-05)");
            }
            String mime = att.getMimeType() != null ? att.getMimeType().trim().toLowerCase(Locale.ROOT) : "";
            if (!allowedMimes.isEmpty() && !allowedMimes.contains(mime)) {
                throw new BadRequestException("Attachment MIME type '" + mime + "' is not permitted on channel " + channelConfig.getChannelId() + " (INV-OMN-05)");
            }
            if ("INFECTED".equalsIgnoreCase(att.getScanStatus())) {
                throw new BadRequestException("Attachment '" + fileName + "' failed security malware scan and was rejected (INV-OMN-05)");
            }
            refs.add(att.getAttachmentId() != null ? att.getAttachmentId().trim() : fileName);
        }
        return refs;
    }

    private OmnichannelChannelConfigEntity getChannelConfigOrThrow(String channelId) {
        String clean = channelId != null ? channelId.trim().toUpperCase(Locale.ROOT) : "";
        return ensureDefaultChannelsLoaded().stream()
                .filter(c -> c.getChannelId().equalsIgnoreCase(clean))
                .findFirst()
                .orElseThrow(() -> new BadRequestException("Unsupported communication channel: " + channelId));
    }

    private List<OmnichannelChannelConfigEntity> ensureDefaultChannelsLoaded() {
        List<OmnichannelChannelConfigEntity> existing = channelConfigRepository.findAll();
        if (!existing.isEmpty()) {
            return existing;
        }
        return List.of(
                OmnichannelChannelConfigEntity.builder()
                        .channelId("IN_APP")
                        .displayName("HirrApp Authenticated In-App Support")
                        .supportedDirection("BIDIRECTIONAL")
                        .providerCode("HIRRAPP_INTERNAL_PORTAL")
                        .providerConfigured(true)
                        .operationalStatus("OPERATIONAL")
                        .identityVerificationMethod("AUTHENTICATED_JWT_SESSION")
                        .supportsReadReceipts(true)
                        .supportsAttachments(true)
                        .maxMessageLength(5000)
                        .maxAttachmentSizeBytes(10485760L)
                        .allowedMimeTypesCsv("application/pdf,image/png,image/jpeg,text/plain")
                        .maxRetryAttempts(3)
                        .retryBackoffSeconds(10)
                        .requiresExplicitConsent(false)
                        .build(),
                OmnichannelChannelConfigEntity.builder()
                        .channelId("EMAIL")
                        .displayName("Enterprise Support Email Relay")
                        .supportedDirection("BIDIRECTIONAL")
                        .providerCode("HIRRAPP_SMTP_RELAY")
                        .providerConfigured(true)
                        .operationalStatus("OPERATIONAL")
                        .identityVerificationMethod("VERIFIED_EMAIL_AND_THREAD_TOKEN")
                        .supportsReadReceipts(false)
                        .supportsAttachments(true)
                        .maxMessageLength(10000)
                        .maxAttachmentSizeBytes(10485760L)
                        .allowedMimeTypesCsv("application/pdf,image/png,image/jpeg,text/plain")
                        .maxRetryAttempts(3)
                        .retryBackoffSeconds(30)
                        .requiresExplicitConsent(true)
                        .build(),
                OmnichannelChannelConfigEntity.builder()
                        .channelId("LIVE_CHAT")
                        .displayName("HirrApp Web Live Chat")
                        .supportedDirection("BIDIRECTIONAL")
                        .providerCode("HIRRAPP_WEBSOCKET_CHAT")
                        .providerConfigured(true)
                        .operationalStatus("OPERATIONAL")
                        .identityVerificationMethod("AUTHENTICATED_SESSION_OR_HANDSHAKE")
                        .supportsReadReceipts(true)
                        .supportsAttachments(true)
                        .maxMessageLength(4000)
                        .maxAttachmentSizeBytes(5242880L)
                        .allowedMimeTypesCsv("application/pdf,image/png,image/jpeg,text/plain")
                        .maxRetryAttempts(2)
                        .retryBackoffSeconds(15)
                        .requiresExplicitConsent(true)
                        .build(),
                OmnichannelChannelConfigEntity.builder()
                        .channelId("SMS_GATEWAY")
                        .displayName("External SMS Gateway (Unconfigured)")
                        .supportedDirection("BIDIRECTIONAL")
                        .providerCode("EXTERNAL_SMS_ADAPTER")
                        .providerConfigured(false)
                        .operationalStatus("UNCONFIGURED")
                        .identityVerificationMethod("VERIFIED_PHONE_OTP")
                        .supportsReadReceipts(false)
                        .supportsAttachments(false)
                        .maxMessageLength(1600)
                        .maxAttachmentSizeBytes(0L)
                        .allowedMimeTypesCsv("")
                        .maxRetryAttempts(3)
                        .retryBackoffSeconds(60)
                        .requiresExplicitConsent(true)
                        .build(),
                OmnichannelChannelConfigEntity.builder()
                        .channelId("WHATSAPP_BUSINESS")
                        .displayName("WhatsApp Business Cloud API (Unconfigured)")
                        .supportedDirection("BIDIRECTIONAL")
                        .providerCode("EXTERNAL_WHATSAPP_ADAPTER")
                        .providerConfigured(false)
                        .operationalStatus("UNCONFIGURED")
                        .identityVerificationMethod("VERIFIED_PHONE_OPT_IN")
                        .supportsReadReceipts(true)
                        .supportsAttachments(true)
                        .maxMessageLength(4096)
                        .maxAttachmentSizeBytes(0L)
                        .allowedMimeTypesCsv("")
                        .maxRetryAttempts(3)
                        .retryBackoffSeconds(60)
                        .requiresExplicitConsent(true)
                        .build()
        );
    }

    private OmnichannelChannelCapabilityDto mapChannelConfigToDto(OmnichannelChannelConfigEntity c) {
        List<String> statuses = new ArrayList<>(List.of(
                "RECEIVED", "ACCEPTED", "QUEUED", "SENDING", "SENT", "DELIVERED", "FAILED", "RETRY_PENDING", "CANCELLED"
        ));
        if (c.isSupportsReadReceipts()) {
            statuses.add("READ");
        }
        List<String> mimes = (c.getAllowedMimeTypesCsv() != null && !c.getAllowedMimeTypesCsv().isBlank())
                ? Arrays.stream(c.getAllowedMimeTypesCsv().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of();

        return OmnichannelChannelCapabilityDto.builder()
                .channelId(c.getChannelId())
                .displayName(c.getDisplayName())
                .supportedDirection(c.getSupportedDirection())
                .providerCode(c.getProviderCode())
                .providerConfigured(c.isProviderConfigured())
                .operationalStatus(c.getOperationalStatus())
                .identityVerificationMethod(c.getIdentityVerificationMethod())
                .supportsReadReceipts(c.isSupportsReadReceipts())
                .supportsAttachments(c.isSupportsAttachments())
                .maxMessageLength(c.getMaxMessageLength())
                .maxAttachmentSizeBytes(c.getMaxAttachmentSizeBytes())
                .allowedMimeTypes(mimes)
                .maxRetryAttempts(c.getMaxRetryAttempts())
                .retryBackoffSeconds(c.getRetryBackoffSeconds())
                .requiresExplicitConsent(c.isRequiresExplicitConsent())
                .supportedDeliveryStatuses(statuses)
                .build();
    }

    private OmnichannelMessageDto mapMessageEntityToDto(
            OmnichannelMessageEntity e,
            OmnichannelChannelConfigEntity cfg,
            boolean deduplicated
    ) {
        List<String> attachments = (e.getAttachmentRefsCsv() != null && !e.getAttachmentRefsCsv().isBlank())
                ? Arrays.stream(e.getAttachmentRefsCsv().split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList()
                : List.of();
        boolean supportsRead = cfg != null && cfg.isSupportsReadReceipts();

        return OmnichannelMessageDto.builder()
                .messageId(e.getMessageId())
                .conversationId(e.getConversationId())
                .ticketReference(e.getTicketReference())
                .companyId(e.getCompanyId())
                .channelId(e.getChannelId())
                .direction(e.getDirection())
                .visibility(e.getVisibility())
                .senderUserId(e.getSenderUserId())
                .senderIdentity(e.getSenderIdentity())
                .senderName(e.getSenderName())
                .senderRole(e.getSenderRole())
                .recipientIdentity(e.getRecipientIdentity())
                .content(e.getSanitizedContent())
                .contentType(e.getContentType())
                .externalMessageId(e.getExternalMessageId())
                .idempotencyKey(e.getIdempotencyKey())
                .replyToMessageId(e.getReplyToMessageId())
                .correlationId(e.getCorrelationId())
                .attachmentReferences(attachments)
                .deliveryStatus(e.getDeliveryStatus())
                .readReceiptSupportStatus(supportsRead ? "SUPPORTED" : "UNSUPPORTED_BY_CHANNEL")
                .failureCategory(e.getFailureCategory())
                .failureReason(e.getFailureReason())
                .attemptCount(e.getAttemptCount())
                .maxAttempts(e.getMaxAttempts())
                .retryEligible(e.isRetryEligible())
                .reconciliationRequired(e.isReconciliationRequired())
                .deduplicated(deduplicated)
                .receivedAt(e.getReceivedAt())
                .queuedAt(e.getQueuedAt())
                .sentAt(e.getSentAt())
                .deliveredAt(e.getDeliveredAt())
                .readAt(e.getReadAt())
                .failedAt(e.getFailedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }

    private OmnichannelHandoffDto mapHandoffToDto(OmnichannelHandoffEntity h) {
        return OmnichannelHandoffDto.builder()
                .handoffId(h.getHandoffId())
                .conversationId(h.getConversationId())
                .ticketReference(h.getTicketReference())
                .companyId(h.getCompanyId())
                .sourceChannel(h.getSourceChannel())
                .targetChannel(h.getTargetChannel())
                .targetEndpoint(h.getTargetEndpoint())
                .initiatedByUserId(h.getInitiatedByUserId())
                .initiatedByEmail(h.getInitiatedByEmail())
                .assignedAgentId(h.getAssignedAgentId())
                .assignedAgentEmail(h.getAssignedAgentEmail())
                .handoffReason(h.getHandoffReason())
                .identityVerified(h.isIdentityVerified())
                .consentVerified(h.isConsentVerified())
                .createdAt(h.getCreatedAt())
                .build();
    }

    private OmnichannelPreferenceDto mapPreferenceToDto(OmnichannelPreferenceEntity p) {
        return OmnichannelPreferenceDto.builder()
                .preferenceId(p.getPreferenceId())
                .userId(p.getUserId())
                .userEmail(p.getUserEmail())
                .companyId(p.getCompanyId())
                .inAppEnabled(p.isInAppEnabled())
                .emailEnabled(p.isEmailEnabled())
                .liveChatEnabled(p.isLiveChatEnabled())
                .smsEnabled(p.isSmsEnabled())
                .whatsappEnabled(p.isWhatsappEnabled())
                .promotionalOptIn(p.isPromotionalOptIn())
                .preferredChannel(p.getPreferredChannel())
                .consentEvidenceRef(p.getConsentEvidenceRef())
                .consentUpdatedAt(p.getConsentUpdatedAt())
                .build();
    }

    private int statusRank(String status) {
        if (status == null) return 0;
        return switch (status.toUpperCase(Locale.ROOT)) {
            case "RECEIVED", "ACCEPTED", "QUEUED" -> 1;
            case "SENDING", "RETRY_PENDING" -> 2;
            case "SENT" -> 3;
            case "DELIVERED" -> 4;
            case "READ" -> 5;
            default -> 0;
        };
    }

    private OmnichannelAuthContext normalizeAuth(OmnichannelAuthContext auth) {
        if (auth == null) {
            return OmnichannelAuthContext.builder()
                    .userRole("ROLE_ANONYMOUS")
                    .authenticated(false)
                    .build();
        }
        String role = auth.getUserRole() != null ? auth.getUserRole().trim().toUpperCase(Locale.ROOT) : "ROLE_ANONYMOUS";
        boolean isAuditor = auth.isAuditor() || role.contains("AUDITOR");
        return OmnichannelAuthContext.builder()
                .userId(auth.getUserId())
                .userEmail(auth.getUserEmail())
                .userName(auth.getUserName())
                .userRole(role)
                .companyId(auth.getCompanyId())
                .authenticated(auth.isAuthenticated())
                .supportStaff(auth.isSupportStaff())
                .admin(auth.isAdmin())
                .auditor(isAuditor)
                .build();
    }

    private void enforceNotAuditor(OmnichannelAuthContext auth) {
        if (auth != null && auth.isAuditor()) {
            throw new AccessDeniedException("Auditor Zero-Mutation Guard: ROLE_SUPPORT_AUDITOR is strictly read-only and cannot send messages, initiate handoffs, or modify preferences (INV-OMN-08)");
        }
    }
}
