package com.hyrrapp.modules.support.email.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.email.dto.*;
import com.hyrrapp.modules.support.email.service.SupportEmailChannelService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto.TicketReopenRequest;
import com.hyrrapp.modules.support.ticket.lifecycle.mutation.service.TicketLifecycleMutationService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class SupportEmailChannelServiceImpl implements SupportEmailChannelService {

    private static final Logger log = LoggerFactory.getLogger(SupportEmailChannelServiceImpl.class);

    private static final Pattern ADDRESS_TOKEN_PATTERN = Pattern.compile("support\\+([A-Z0-9_-]+)@", Pattern.CASE_INSENSITIVE);
    private static final Pattern SUBJECT_REF_PATTERN = Pattern.compile("(?:\\[|\\b)((?:HIRR|TICK)-[A-Z0-9]{8})(?:\\]|\\b)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HEADER_MSGID_REF_PATTERN = Pattern.compile("<hirr\\.((?:HIRR|TICK)-[A-Z0-9]{8})\\.", Pattern.CASE_INSENSITIVE);

    private final ObjectMapper objectMapper;
    private final SupportTicketService supportTicketService;
    private final SupportConversationService supportConversationService;
    private final TicketHistoryService ticketHistoryService;
    private final TicketLifecycleMutationService ticketLifecycleMutationService;

    // In-memory thread-safe state stores
    private final Map<String, List<EmailDeliveryRecordDto>> deliveriesByTicket = new ConcurrentHashMap<>();
    private final Map<String, EmailDeliveryRecordDto> deliveriesById = new ConcurrentHashMap<>();
    private final Map<String, EmailThreadCorrelationDto> correlationByTicket = new ConcurrentHashMap<>();
    private final Map<String, String> messageIdToTicketRef = new ConcurrentHashMap<>();
    private final Set<String> processedMessageIds = ConcurrentHashMap.newKeySet();
    private final Set<String> processedProviderEventIds = ConcurrentHashMap.newKeySet();

    private final AtomicLong deliverySeq = new AtomicLong(2000);

    public SupportEmailChannelServiceImpl(
            ObjectMapper objectMapper,
            @Lazy SupportTicketService supportTicketService,
            @Lazy SupportConversationService supportConversationService,
            @Lazy TicketHistoryService ticketHistoryService,
            @Lazy TicketLifecycleMutationService ticketLifecycleMutationService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.supportConversationService = supportConversationService;
        this.ticketHistoryService = ticketHistoryService;
        this.ticketLifecycleMutationService = ticketLifecycleMutationService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-email-channel-sync-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("seedDeliveries")) {
                        for (JsonNode delNode : root.get("seedDeliveries")) {
                            EmailDeliveryRecordDto del = EmailDeliveryRecordDto.builder()
                                    .id(delNode.path("id").asText())
                                    .ticketReference(delNode.path("ticketReference").asText())
                                    .conversationMessageId(delNode.hasNonNull("conversationMessageId") ? delNode.path("conversationMessageId").asText() : null)
                                    .recipientEmail(delNode.path("recipientEmail").asText())
                                    .recipientName(delNode.path("recipientName").asText("Customer"))
                                    .subject(delNode.path("subject").asText())
                                    .messageId(delNode.path("messageId").asText())
                                    .inReplyTo(delNode.hasNonNull("inReplyTo") ? delNode.path("inReplyTo").asText() : null)
                                    .status(delNode.path("status").asText("SENT"))
                                    .attemptCount(delNode.path("attemptCount").asInt(1))
                                    .retryPermitted(delNode.path("retryPermitted").asBoolean(false))
                                    .failureReason(delNode.hasNonNull("failureReason") ? delNode.path("failureReason").asText() : null)
                                    .sentAt(delNode.hasNonNull("sentAt") ? Instant.parse(delNode.path("sentAt").asText()) : null)
                                    .lastAttemptAt(delNode.hasNonNull("lastAttemptAt") ? Instant.parse(delNode.path("lastAttemptAt").asText()) : Instant.now())
                                    .deliveredAt(delNode.hasNonNull("deliveredAt") ? Instant.parse(delNode.path("deliveredAt").asText()) : null)
                                    .failedAt(delNode.hasNonNull("failedAt") ? Instant.parse(delNode.path("failedAt").asText()) : null)
                                    .createdAt(delNode.hasNonNull("createdAt") ? Instant.parse(delNode.path("createdAt").asText()) : Instant.now())
                                    .build();

                            deliveriesById.put(del.getId(), del);
                            deliveriesByTicket.computeIfAbsent(del.getTicketReference(), k -> new CopyOnWriteArrayList<>()).add(del);
                            if (del.getMessageId() != null) {
                                messageIdToTicketRef.put(del.getMessageId(), del.getTicketReference());
                            }
                        }
                    }
                }
                log.info("Initialized SupportEmailChannelService with {} seed delivery records", deliveriesById.size());
            } else {
                initFallback();
            }
        } catch (Exception e) {
            log.warn("Could not load support-email-channel-sync-catalog.json: {}", e.getMessage());
            initFallback();
        }
    }

    private void initFallback() {
        if (!deliveriesById.isEmpty()) return;

        EmailDeliveryRecordDto d1 = EmailDeliveryRecordDto.builder()
                .id("DELV-1001")
                .ticketReference("HIRR-7K4P9X2M")
                .conversationMessageId("MSG-001")
                .recipientEmail("agent.triage@hyrrapp.com")
                .recipientName("Alex Mercer")
                .subject("Re: [HIRR-7K4P9X2M] Cannot modify company billing signatory")
                .messageId("<hirr.HIRR-7K4P9X2M.msg001@mail.hirrapp.com>")
                .inReplyTo("<20261113161000.abc1@client.com>")
                .status("DELIVERED")
                .attemptCount(1)
                .lastAttemptAt(Instant.now())
                .sentAt(Instant.now())
                .deliveredAt(Instant.now())
                .retryPermitted(false)
                .createdAt(Instant.now())
                .build();
        deliveriesById.put(d1.getId(), d1);
        deliveriesByTicket.computeIfAbsent(d1.getTicketReference(), k -> new CopyOnWriteArrayList<>()).add(d1);
        messageIdToTicketRef.put(d1.getMessageId(), d1.getTicketReference());

        EmailDeliveryRecordDto d3 = EmailDeliveryRecordDto.builder()
                .id("DELV-1003")
                .ticketReference("HIRR-9B2N5V8K")
                .conversationMessageId("MSG-005")
                .recipientEmail("billing.user@company.com")
                .recipientName("Billing Admin")
                .subject("Re: [HIRR-9B2N5V8K] Subscription invoice payment discrepancy")
                .messageId("<hirr.HIRR-9B2N5V8K.msg005@mail.hirrapp.com>")
                .inReplyTo("<20261113180000.err1@company.com>")
                .status("FAILED")
                .attemptCount(3)
                .lastAttemptAt(Instant.now())
                .failedAt(Instant.now())
                .failureReason("SMTP 550 5.1.1 Recipient mailbox temporarily unavailable")
                .retryPermitted(true)
                .createdAt(Instant.now())
                .build();
        deliveriesById.put(d3.getId(), d3);
        deliveriesByTicket.computeIfAbsent(d3.getTicketReference(), k -> new CopyOnWriteArrayList<>()).add(d3);
        messageIdToTicketRef.put(d3.getMessageId(), d3.getTicketReference());
    }

    @Override
    public InboundEmailResultDto processInboundEmail(InboundEmailRequest request) {
        if (request == null) {
            throw new BadRequestException("Inbound email request cannot be null");
        }
        if (request.getMessageId() == null || request.getMessageId().trim().isBlank()) {
            throw new BadRequestException("Inbound email Message-ID is required");
        }
        if (request.getSenderEmail() == null || request.getSenderEmail().trim().isBlank()) {
            throw new BadRequestException("Sender email address is required");
        }
        if (request.getSubject() == null || request.getSubject().trim().isBlank()) {
            throw new BadRequestException("Email subject is required");
        }

        String msgId = request.getMessageId().trim();
        String eventId = request.getProviderEventId() != null ? request.getProviderEventId().trim() : null;

        // 1. Idempotency Check
        if (isDuplicate(msgId, eventId)) {
            log.info("Inbound email duplicate detected: messageId={}, eventId={}. Skipping duplicate ingestion.", msgId, eventId);
            return InboundEmailResultDto.builder()
                    .status("DUPLICATE_IGNORED")
                    .messageId(msgId)
                    .isNewTicket(false)
                    .description("Duplicate message or provider event already processed")
                    .processedAt(Instant.now())
                    .build();
        }

        // Register idempotency tokens
        processedMessageIds.add(msgId);
        if (eventId != null && !eventId.isBlank()) {
            processedProviderEventIds.add(eventId);
        }

        // 2. Multi-Strategy Thread Correlation
        String correlatedTicketRef = correlateTicketReference(request);
        TicketDto targetTicket = null;

        if (correlatedTicketRef != null) {
            targetTicket = supportTicketService.findTicketByReference(correlatedTicketRef).orElse(null);
        }

        // 3. Existing Ticket Reply Ingestion
        if (targetTicket != null) {
            String ticketRef = targetTicket.getPublicReference();
            log.info("Correlated inbound email {} to existing ticket {}", msgId, ticketRef);

            // Reopen ticket if resolved/closed
            if ("RESOLVED".equalsIgnoreCase(targetTicket.getStatus()) || "CLOSED".equalsIgnoreCase(targetTicket.getStatus())) {
                try {
                    if (ticketLifecycleMutationService != null) {
                        ticketLifecycleMutationService.reopenTicket(
                                ticketRef,
                                TicketReopenRequest.builder().reason("Customer replied via email to resolved ticket").build(),
                                targetTicket.getRequesterUserId() != null ? targetTicket.getRequesterUserId() : 999L,
                                request.getSenderEmail(),
                                request.getSenderName() != null ? request.getSenderName() : "Customer",
                                false,
                                "email-inbound-gateway"
                        );
                    }
                } catch (Exception e) {
                    log.warn("Failed to auto-reopen ticket {} on email reply: {}", ticketRef, e.getMessage());
                }
            }

            // Extract content body
            String content = resolveBodyContent(request);

            // Post public message to conversation
            CreateSupportMessageRequest msgReq = new CreateSupportMessageRequest(content, "email_" + msgId);
            SupportMessageDto postedMsg = supportConversationService.postMessage(
                    ticketRef,
                    msgReq,
                    targetTicket.getRequesterUserId() != null ? targetTicket.getRequesterUserId() : 999L,
                    request.getSenderEmail(),
                    request.getSenderName() != null ? request.getSenderName() : "Customer",
                    "ROLE_USER",
                    false,
                    targetTicket.getCompanyId()
            );

            // Update thread correlation
            updateThreadCorrelation(ticketRef, msgId, true);
            messageIdToTicketRef.put(msgId, ticketRef);

            // Timeline Audit History
            if (ticketHistoryService != null) {
                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .publicReference(ticketRef)
                        .activityType("EMAIL_REPLY_INGESTED")
                        .summary("Customer replied via email: " + request.getSubject())
                        .description("Ingested inbound email message " + msgId + " from " + request.getSenderEmail())
                        .visibility("CUSTOMER_VISIBLE")
                        .actorUserId(targetTicket.getRequesterUserId() != null ? targetTicket.getRequesterUserId() : 999L)
                        .actorEmail(request.getSenderEmail())
                        .actorDisplayName(request.getSenderName() != null ? request.getSenderName() : "Customer")
                        .actorType("CUSTOMER")
                        .build());
            }

            return InboundEmailResultDto.builder()
                    .status("CORRELATED_TO_EXISTING_TICKET")
                    .ticketReference(ticketRef)
                    .messageId(msgId)
                    .conversationMessageId(postedMsg != null ? postedMsg.getMessageId() : null)
                    .isNewTicket(false)
                    .correlationStrategy(resolveStrategyName(request, ticketRef))
                    .description("Successfully appended email reply to existing ticket conversation")
                    .processedAt(Instant.now())
                    .build();
        }

        // 4. New Ticket Creation via Email Inbound
        log.info("No matching thread correlation found for email {}. Creating new support ticket.", msgId);
        String body = resolveBodyContent(request);

        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject(request.getSubject().trim())
                .description(body.length() >= 10 ? body : body + " (Received via support email channel)")
                .channel("EMAIL")
                .priority("NORMAL")
                .build();

        TicketDto newTicket = supportTicketService.createTicket(
                createReq,
                999L,
                request.getSenderEmail(),
                request.getSenderName() != null ? request.getSenderName() : "Customer",
                "email-inbound-gateway"
        );

        String newRef = newTicket.getPublicReference();

        // Initialize thread correlation
        EmailThreadCorrelationDto corr = EmailThreadCorrelationDto.builder()
                .ticketReference(newRef)
                .rootMessageId(msgId)
                .lastInboundMessageId(msgId)
                .tokenizedAddress("support+" + newRef + "@hirrapp.com")
                .messageIdHistory(new CopyOnWriteArrayList<>(List.of(msgId)))
                .build();
        correlationByTicket.put(newRef, corr);
        messageIdToTicketRef.put(msgId, newRef);

        // Timeline Audit History
        if (ticketHistoryService != null) {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .publicReference(newRef)
                    .activityType("TICKET_CREATED_FROM_EMAIL")
                    .summary("Support ticket created from inbound email: " + request.getSubject())
                    .description("Received from " + request.getSenderEmail() + " with Message-ID " + msgId)
                    .visibility("CUSTOMER_VISIBLE")
                    .actorUserId(999L)
                    .actorEmail(request.getSenderEmail())
                    .actorDisplayName(request.getSenderName() != null ? request.getSenderName() : "Customer")
                    .actorType("CUSTOMER")
                    .build());
        }

        return InboundEmailResultDto.builder()
                .status("CREATED_NEW_TICKET")
                .ticketReference(newRef)
                .messageId(msgId)
                .isNewTicket(true)
                .correlationStrategy("NONE_NEW_THREAD")
                .description("Created new support ticket from inbound email")
                .processedAt(Instant.now())
                .build();
    }

    @Override
    public EmailDeliveryRecordDto dispatchOutboundTicketReply(String ticketReference, SupportMessageDto message) {
        if (message == null) {
            throw new BadRequestException("Support message cannot be null for outbound email dispatch");
        }

        // STRICT SECURITY INVARIANT: Internal notes (Module 34) must NEVER be dispatched to customer email!
        if (!"PUBLIC".equalsIgnoreCase(message.getVisibility())) {
            log.error("SECURITY VIOLATION BLOCKED: Attempted to dispatch private staff note/message via outbound email! ticket={}, msgId={}, visibility={}",
                    ticketReference, message.getMessageId(), message.getVisibility());
            throw new SecurityException("Security violation: Only PUBLIC customer conversation messages can be dispatched via outbound email. Internal notes are strictly prohibited.");
        }

        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketReference));

        String outboundMsgId = "<hirr." + ticketReference + "." + deliverySeq.incrementAndGet() + "@mail.hirrapp.com>";
        EmailThreadCorrelationDto corr = getThreadCorrelation(ticketReference);
        String inReplyTo = corr.getLastInboundMessageId();

        String deliveryId = "DELV-" + deliverySeq.get();
        EmailDeliveryRecordDto record = EmailDeliveryRecordDto.builder()
                .id(deliveryId)
                .ticketReference(ticketReference)
                .conversationMessageId(message.getMessageId())
                .recipientEmail(ticket.getRequesterEmail())
                .recipientName(ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer")
                .subject("Re: [" + ticketReference + "] " + ticket.getSubject())
                .messageId(outboundMsgId)
                .inReplyTo(inReplyTo)
                .status("SENT")
                .attemptCount(1)
                .sentAt(Instant.now())
                .lastAttemptAt(Instant.now())
                .retryPermitted(false)
                .createdAt(Instant.now())
                .build();

        deliveriesById.put(deliveryId, record);
        deliveriesByTicket.computeIfAbsent(ticketReference, k -> new CopyOnWriteArrayList<>()).add(record);

        // Update thread correlation
        updateThreadCorrelation(ticketReference, outboundMsgId, false);
        messageIdToTicketRef.put(outboundMsgId, ticketReference);

        log.info("Dispatched outbound email {} for ticket {} to {}", outboundMsgId, ticketReference, ticket.getRequesterEmail());

        // Timeline Audit History
        if (ticketHistoryService != null) {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .publicReference(ticketReference)
                    .activityType("EMAIL_DISPATCH_SENT")
                    .summary("Support reply dispatched via email to " + ticket.getRequesterEmail())
                    .description("Dispatched outbound email " + outboundMsgId + " for reply " + message.getMessageId())
                    .visibility("CUSTOMER_VISIBLE")
                    .actorUserId(message.getSenderUserId())
                    .actorEmail(message.getSenderEmail())
                    .actorDisplayName(message.getSenderName())
                    .actorType("AGENT")
                    .build());
        }

        return record;
    }

    @Override
    public List<EmailDeliveryRecordDto> getDeliveriesForTicket(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            return Collections.emptyList();
        }
        return deliveriesByTicket.getOrDefault(ticketReference, Collections.emptyList())
                .stream()
                .sorted(Comparator.comparing(EmailDeliveryRecordDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public EmailDeliveryRecordDto retryEmailDelivery(String ticketReference, String deliveryId, Long callerUserId, String callerRole) {
        // Zero-mutation auditor guard
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            log.warn("Auditor zero-mutation guard: Quality auditor {} attempted email delivery retry on {}", callerUserId, deliveryId);
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot retry email deliveries");
        }

        EmailDeliveryRecordDto existing = deliveriesById.get(deliveryId);
        if (existing == null) {
            throw new ResourceNotFoundException("Email delivery record not found: " + deliveryId);
        }

        if (!existing.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new BadRequestException("Delivery record " + deliveryId + " does not belong to ticket " + ticketReference);
        }

        if (!"FAILED".equalsIgnoreCase(existing.getStatus()) && !"BOUNCED".equalsIgnoreCase(existing.getStatus()) && !existing.isRetryPermitted()) {
            throw new BadRequestException("Delivery attempt " + deliveryId + " is in status '" + existing.getStatus() + "' and is not eligible for retry.");
        }

        // Apply retry
        existing.setAttemptCount(existing.getAttemptCount() + 1);
        existing.setStatus("SENT");
        existing.setLastAttemptAt(Instant.now());
        existing.setSentAt(Instant.now());
        existing.setFailureReason(null);
        existing.setRetryPermitted(false);

        log.info("Retried outbound email delivery {} for ticket {} (attempt #{})", deliveryId, ticketReference, existing.getAttemptCount());

        if (ticketHistoryService != null) {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .publicReference(ticketReference)
                    .activityType("EMAIL_DELIVERY_RETRIED")
                    .summary("Outbound email delivery retried for " + existing.getRecipientEmail())
                    .description("Manual retry executed for delivery " + deliveryId + " (attempt " + existing.getAttemptCount() + ")")
                    .visibility("STAFF_ONLY")
                    .actorUserId(callerUserId)
                    .actorDisplayName("Support Staff")
                    .actorType(callerRole != null ? callerRole : "ROLE_SUPPORT_AGENT")
                    .build());
        }

        return existing;
    }

    @Override
    public EmailDeliveryRecordDto updateDeliveryStatus(EmailDeliveryStatusWebhookRequest request) {
        if (request == null || request.getProviderEventId() == null) {
            throw new BadRequestException("Webhook event request cannot be null");
        }

        // Idempotency on provider event
        if (processedProviderEventIds.contains(request.getProviderEventId())) {
            log.info("Duplicate delivery status event ignored: {}", request.getProviderEventId());
            if (request.getDeliveryId() != null && deliveriesById.containsKey(request.getDeliveryId())) {
                return deliveriesById.get(request.getDeliveryId());
            }
            return null;
        }
        processedProviderEventIds.add(request.getProviderEventId());

        EmailDeliveryRecordDto target = null;
        if (request.getDeliveryId() != null) {
            target = deliveriesById.get(request.getDeliveryId());
        }
        if (target == null && request.getProviderMessageId() != null) {
            target = deliveriesById.values().stream()
                    .filter(d -> request.getProviderMessageId().equalsIgnoreCase(d.getMessageId()))
                    .findFirst()
                    .orElse(null);
        }

        if (target == null) {
            log.warn("Delivery record not found for webhook status update: delId={}, msgId={}",
                    request.getDeliveryId(), request.getProviderMessageId());
            return null;
        }

        String newStatus = request.getStatus().toUpperCase();
        target.setStatus(newStatus);
        target.setLastAttemptAt(request.getTimestamp() != null ? request.getTimestamp() : Instant.now());

        if ("DELIVERED".equals(newStatus)) {
            target.setDeliveredAt(request.getTimestamp() != null ? request.getTimestamp() : Instant.now());
            target.setRetryPermitted(false);
            target.setFailureReason(null);
        } else if ("FAILED".equals(newStatus) || "BOUNCED".equals(newStatus)) {
            target.setFailedAt(request.getTimestamp() != null ? request.getTimestamp() : Instant.now());
            target.setFailureReason(request.getReason() != null ? request.getReason() : "Provider reported delivery failure (" + request.getErrorCode() + ")");
            target.setRetryPermitted(true);
        }

        log.info("Updated email delivery {} to status {}", target.getId(), newStatus);
        return target;
    }

    @Override
    public EmailThreadCorrelationDto getThreadCorrelation(String ticketReference) {
        return correlationByTicket.computeIfAbsent(ticketReference, ref -> EmailThreadCorrelationDto.builder()
                .ticketReference(ref)
                .tokenizedAddress("support+" + ref + "@hirrapp.com")
                .messageIdHistory(new CopyOnWriteArrayList<>())
                .build());
    }

    @Override
    public String correlateTicketReference(InboundEmailRequest request) {
        if (request == null) return null;

        // Strategy 1: Tokenized recipient email (e.g. support+HIRR-7K4P9X2M@hirrapp.com)
        if (request.getRecipientEmail() != null) {
            Matcher m = ADDRESS_TOKEN_PATTERN.matcher(request.getRecipientEmail());
            if (m.find()) {
                String token = m.group(1).toUpperCase();
                if (isValidTicketRefPattern(token)) return token;
            }
        }
        if (request.getChannelAddress() != null) {
            Matcher m = ADDRESS_TOKEN_PATTERN.matcher(request.getChannelAddress());
            if (m.find()) {
                String token = m.group(1).toUpperCase();
                if (isValidTicketRefPattern(token)) return token;
            }
        }

        // Strategy 2: In-Reply-To header
        if (request.getInReplyTo() != null && !request.getInReplyTo().isBlank()) {
            String inReplyTo = request.getInReplyTo().trim();
            if (messageIdToTicketRef.containsKey(inReplyTo)) {
                return messageIdToTicketRef.get(inReplyTo);
            }
            Matcher m = HEADER_MSGID_REF_PATTERN.matcher(inReplyTo);
            if (m.find()) {
                String token = m.group(1).toUpperCase();
                if (isValidTicketRefPattern(token)) return token;
            }
        }

        // Strategy 3: References header
        if (request.getReferences() != null && !request.getReferences().isBlank()) {
            String refs = request.getReferences().trim();
            for (String part : refs.split("\\s+")) {
                if (messageIdToTicketRef.containsKey(part)) {
                    return messageIdToTicketRef.get(part);
                }
                Matcher m = HEADER_MSGID_REF_PATTERN.matcher(part);
                if (m.find()) {
                    String token = m.group(1).toUpperCase();
                    if (isValidTicketRefPattern(token)) return token;
                }
            }
        }

        // Strategy 4: Fallback Subject pattern matching (e.g. [HIRR-7K4P9X2M] or HIRR-7K4P9X2M)
        if (request.getSubject() != null && !request.getSubject().isBlank()) {
            Matcher m = SUBJECT_REF_PATTERN.matcher(request.getSubject());
            if (m.find()) {
                String token = m.group(1).toUpperCase();
                if (isValidTicketRefPattern(token)) return token;
            }
        }

        return null;
    }

    @Override
    public boolean isDuplicate(String messageId, String providerEventId) {
        if (messageId != null && processedMessageIds.contains(messageId.trim())) {
            return true;
        }
        if (providerEventId != null && processedProviderEventIds.contains(providerEventId.trim())) {
            return true;
        }
        return false;
    }

    private boolean isValidTicketRefPattern(String candidate) {
        return candidate != null && (candidate.startsWith("HIRR-") || candidate.startsWith("TICK-")) && candidate.length() == 13;
    }

    private String resolveStrategyName(InboundEmailRequest request, String resolvedRef) {
        if (request.getRecipientEmail() != null && request.getRecipientEmail().toUpperCase().contains(resolvedRef)) {
            return "RECIPIENT_ADDRESS_TOKEN";
        }
        if (request.getInReplyTo() != null && request.getInReplyTo().toUpperCase().contains(resolvedRef)) {
            return "IN_REPLY_TO_HEADER";
        }
        if (request.getReferences() != null && request.getReferences().toUpperCase().contains(resolvedRef)) {
            return "REFERENCES_HEADER";
        }
        if (request.getSubject() != null && request.getSubject().toUpperCase().contains(resolvedRef)) {
            return "SUBJECT_PATTERN_FALLBACK";
        }
        return "UNKNOWN_CORRELATION";
    }

    private void updateThreadCorrelation(String ticketRef, String messageId, boolean isInbound) {
        EmailThreadCorrelationDto corr = getThreadCorrelation(ticketRef);
        if (isInbound) {
            corr.setLastInboundMessageId(messageId);
        } else {
            corr.setLastOutboundMessageId(messageId);
        }
        if (corr.getRootMessageId() == null) {
            corr.setRootMessageId(messageId);
        }
        if (!corr.getMessageIdHistory().contains(messageId)) {
            corr.getMessageIdHistory().add(messageId);
        }
    }

    private String resolveBodyContent(InboundEmailRequest request) {
        if (request.getBodyText() != null && !request.getBodyText().isBlank()) {
            return request.getBodyText().trim();
        }
        if (request.getBodyHtml() != null && !request.getBodyHtml().isBlank()) {
            // Strip HTML tags for clean text content
            return request.getBodyHtml().replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim();
        }
        return "(No message body content provided)";
    }
}
