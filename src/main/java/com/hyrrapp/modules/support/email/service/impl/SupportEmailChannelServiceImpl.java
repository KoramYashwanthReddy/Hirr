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
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.common.persistence.PostgresIdempotentInsert;
import com.hyrrapp.modules.support.email.persistence.entity.SupportInboundEmailEventEntity;
import com.hyrrapp.modules.support.email.persistence.repository.SupportInboundEmailEventRepository;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    private final EmailCommunicationService emailCommunicationService;
    private final SupportInboundEmailEventRepository inboundEmailEventRepository;
    private final PostgresIdempotentInsert postgresIdempotentInsert;

    // In-memory thread-safe state stores
    private final Map<String, List<EmailDeliveryRecordDto>> deliveriesByTicket = new ConcurrentHashMap<>();
    private final Map<String, EmailDeliveryRecordDto> deliveriesById = new ConcurrentHashMap<>();
    private final Map<String, EmailThreadCorrelationDto> correlationByTicket = new ConcurrentHashMap<>();
    private final Map<String, String> messageIdToTicketRef = new ConcurrentHashMap<>();
    private final Set<String> processedMessageIds = ConcurrentHashMap.newKeySet();
    private final Set<String> processedProviderEventIds = ConcurrentHashMap.newKeySet();

    private final AtomicLong deliverySeq = new AtomicLong(2000);

    @Autowired
    public SupportEmailChannelServiceImpl(
            ObjectMapper objectMapper,
            @Lazy SupportTicketService supportTicketService,
            @Lazy SupportConversationService supportConversationService,
            @Lazy TicketHistoryService ticketHistoryService,
            @Lazy TicketLifecycleMutationService ticketLifecycleMutationService,
            @Lazy EmailCommunicationService emailCommunicationService,
            SupportInboundEmailEventRepository inboundEmailEventRepository,
            PostgresIdempotentInsert postgresIdempotentInsert) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.supportConversationService = supportConversationService;
        this.ticketHistoryService = ticketHistoryService;
        this.ticketLifecycleMutationService = ticketLifecycleMutationService;
        this.emailCommunicationService = emailCommunicationService;
        this.inboundEmailEventRepository = inboundEmailEventRepository;
        this.postgresIdempotentInsert = postgresIdempotentInsert;
    }

    public SupportEmailChannelServiceImpl(ObjectMapper objectMapper,
            SupportTicketService supportTicketService, SupportConversationService supportConversationService,
            TicketHistoryService ticketHistoryService, TicketLifecycleMutationService ticketLifecycleMutationService,
            EmailCommunicationService emailCommunicationService) {
        this(objectMapper, supportTicketService, supportConversationService, ticketHistoryService,
                ticketLifecycleMutationService, emailCommunicationService, null, null);
    }

    public SupportEmailChannelServiceImpl(ObjectMapper objectMapper,
            SupportTicketService supportTicketService, SupportConversationService supportConversationService,
            TicketHistoryService ticketHistoryService, TicketLifecycleMutationService ticketLifecycleMutationService) {
        this(objectMapper, supportTicketService, supportConversationService, ticketHistoryService,
                ticketLifecycleMutationService, null, null, null);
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
    @Transactional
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

        SupportInboundEmailEventEntity claimedEvent = null;
        if (inboundEmailEventRepository != null) {
            claimedEvent = claimInboundEmail(request, msgId, eventId);
            if (claimedEvent == null) {
                return duplicateInboundResult(msgId);
            }
        } else {
            // Test-only fallback when persistence is not configured.
            processedMessageIds.add(msgId);
            if (eventId != null && !eventId.isBlank()) processedProviderEventIds.add(eventId);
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
            completeInboundEmail(claimedEvent, ticketRef);
            if (inboundEmailEventRepository == null) {
                updateThreadCorrelation(ticketRef, msgId, true);
                messageIdToTicketRef.put(msgId, ticketRef);
            }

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

        completeInboundEmail(claimedEvent, newRef);

        // Initialize thread correlation
        EmailThreadCorrelationDto corr = EmailThreadCorrelationDto.builder()
                .ticketReference(newRef)
                .rootMessageId(msgId)
                .lastInboundMessageId(msgId)
                .tokenizedAddress("support+" + newRef + "@hirrapp.com")
                .messageIdHistory(new CopyOnWriteArrayList<>(List.of(msgId)))
                .build();
        if (inboundEmailEventRepository == null) {
            correlationByTicket.put(newRef, corr);
            messageIdToTicketRef.put(msgId, newRef);
        }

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

        if (emailCommunicationService == null) {
            throw new IllegalStateException("Durable email delivery service is required for support replies");
        }
        String normalizedReference = ticket.getPublicReference() != null
                ? ticket.getPublicReference().trim().toUpperCase(Locale.ROOT) : ticketReference.trim().toUpperCase(Locale.ROOT);
        String idempotencyKey = "support-reply:" + normalizedReference + ":" + message.getMessageId();
        Map<String, Object> templateVariables = new HashMap<>();
        templateVariables.put("name", ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer");
        templateVariables.put("noticeTitle", "A support agent replied to your ticket");
        templateVariables.put("noticePriority", "Support update");
        templateVariables.put("noticeRef", normalizedReference);
        templateVariables.put("message", message.getContent());
        EmailResponse queued = emailCommunicationService.sendEmail(SendEmailRequest.builder()
                .userId(ticket.getRequesterUserId())
                .recipientEmail(ticket.getRequesterEmail())
                .recipientName(ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer")
                .emailType(EmailType.GENERAL)
                .subject("Re: [" + normalizedReference + "] " + ticket.getSubject())
                .templateVariables(templateVariables)
                .relatedResourceType("SUPPORT_TICKET_REPLY")
                .relatedResourceId(ticket.getId())
                .idempotencyKey(idempotencyKey)
                .build());
        if (queued == null) {
            EmailDeliveryRecordDto suppressed = EmailDeliveryRecordDto.builder()
                    .id("SUPPRESSED-" + normalizedReference + "-" + message.getMessageId())
                    .ticketReference(normalizedReference)
                    .conversationMessageId(message.getMessageId())
                    .recipientEmail(ticket.getRequesterEmail())
                    .recipientName(ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer")
                    .subject("Re: [" + normalizedReference + "] " + ticket.getSubject())
                    .status("SUPPRESSED").attemptCount(0).retryPermitted(false).createdAt(Instant.now()).build();
            deliveriesById.put(suppressed.getId(), suppressed);
            deliveriesByTicket.computeIfAbsent(normalizedReference, k -> new CopyOnWriteArrayList<>()).add(suppressed);
            return suppressed;
        }

        EmailDeliveryRecordDto record = EmailDeliveryRecordDto.builder()
                .id("EMAIL-" + queued.getId())
                .ticketReference(normalizedReference)
                .conversationMessageId(message.getMessageId())
                .recipientEmail(ticket.getRequesterEmail())
                .recipientName(ticket.getRequesterName() != null ? ticket.getRequesterName() : "Customer")
                .subject("Re: [" + ticketReference + "] " + ticket.getSubject())
                .messageId(queued.getProviderMessageId())
                .status(queued.getStatus() != null ? queued.getStatus().name() : "QUEUED")
                .attemptCount(queued.getAttemptCount())
                .sentAt(toInstant(queued.getSentAt()))
                .lastAttemptAt(toInstant(queued.getLastAttemptAt()))
                .failedAt(toInstant(queued.getFailedAt()))
                .failureReason(queued.getFailureReason())
                .retryPermitted(queued.getStatus() == EmailStatus.FAILED && queued.getAttemptCount() < 5)
                .createdAt(toInstant(queued.getCreatedAt()))
                .build();

        deliveriesById.put(record.getId(), record);
        deliveriesByTicket.computeIfAbsent(normalizedReference, k -> new CopyOnWriteArrayList<>()).add(record);

        // Update thread correlation
        log.info("Queued support reply email {} for ticket {}", queued.getId(), normalizedReference);

        // Timeline Audit History
        if (ticketHistoryService != null) {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .publicReference(ticketReference)
                    .ticketId(ticket.getId())
                    .activityType("EMAIL_DISPATCH_QUEUED")
                    .summary("Support reply email queued for delivery")
                    .description("Queued email " + queued.getId() + " for conversation message " + message.getMessageId())
                    .visibility("INTERNAL_ONLY")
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
        if (emailCommunicationService != null) {
            TicketDto ticket = supportTicketService.findTicketByReference(ticketReference.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketReference));
            List<EmailDeliveryRecordDto> persisted = emailCommunicationService
                    .getEmailsForResource("SUPPORT_TICKET_REPLY", ticket.getId()).stream()
                    .map(email -> toDeliveryDto(email, ticket)).toList();
            List<EmailDeliveryRecordDto> seeded = Collections.emptyList();
            List<EmailDeliveryRecordDto> result = new ArrayList<>(persisted);
            result.addAll(seeded);
            return result.stream().sorted(Comparator.comparing(EmailDeliveryRecordDto::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder()))).toList();
        }
        return deliveriesByTicket.getOrDefault(ticketReference, Collections.emptyList())
                .stream()
                .sorted(Comparator.comparing(EmailDeliveryRecordDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    private EmailDeliveryRecordDto toDeliveryDto(EmailResponse email, TicketDto ticket) {
        String conversationMessageId = null;
        String keyPrefix = "support-reply:" + ticket.getPublicReference() + ":";
        if (email.getIdempotencyKey() != null && email.getIdempotencyKey().startsWith(keyPrefix)) {
            conversationMessageId = email.getIdempotencyKey().substring(keyPrefix.length());
        }
        return EmailDeliveryRecordDto.builder()
                .id("EMAIL-" + email.getId())
                .ticketReference(ticket.getPublicReference())
                .conversationMessageId(conversationMessageId)
                .recipientEmail(email.getRecipientEmail())
                .recipientName(email.getRecipientName())
                .subject(email.getSubject())
                .messageId(email.getProviderMessageId())
                .status(email.getStatus() != null ? email.getStatus().name() : "QUEUED")
                .attemptCount(email.getAttemptCount())
                .lastAttemptAt(toInstant(email.getLastAttemptAt()))
                .sentAt(toInstant(email.getSentAt()))
                .failedAt(toInstant(email.getFailedAt()))
                .failureReason(email.getFailureReason())
                .retryPermitted(email.getStatus() == EmailStatus.FAILED && email.getAttemptCount() < 5)
                .createdAt(toInstant(email.getCreatedAt()))
                .build();
    }

    private Instant toInstant(java.time.LocalDateTime dateTime) {
        return dateTime != null ? dateTime.atZone(java.time.ZoneId.systemDefault()).toInstant() : null;
    }

    @Override
    public EmailDeliveryRecordDto retryEmailDelivery(String ticketReference, String deliveryId, Long callerUserId, String callerRole) {
        // Zero-mutation auditor guard
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            log.warn("Auditor zero-mutation guard: Quality auditor {} attempted email delivery retry on {}", callerUserId, deliveryId);
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot retry email deliveries");
        }

        if (deliveryId != null && deliveryId.startsWith("EMAIL-") && emailCommunicationService != null) {
            TicketDto ticket = supportTicketService.findTicketByReference(ticketReference.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Ticket not found: " + ticketReference));
            long emailId;
            try {
                emailId = Long.parseLong(deliveryId.substring("EMAIL-".length()));
            } catch (NumberFormatException ex) {
                throw new ResourceNotFoundException("Email delivery record not found: " + deliveryId);
            }
            EmailResponse retried = emailCommunicationService.retryFailedEmailForResource(
                    emailId, "SUPPORT_TICKET_REPLY", ticket.getId());
            EmailDeliveryRecordDto mapped = toDeliveryDto(retried, ticket);
            if (ticketHistoryService != null) {
                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .ticketId(ticket.getId()).publicReference(ticket.getPublicReference())
                        .activityType("EMAIL_DELIVERY_RETRY_QUEUED")
                        .summary("Support reply email retry queued")
                        .description("Queued retry for email delivery " + deliveryId)
                        .visibility("INTERNAL_ONLY").actorUserId(callerUserId)
                        .actorType(callerRole != null ? callerRole : "ROLE_SUPPORT_AGENT").build());
            }
            return mapped;
        }
        if (emailCommunicationService != null) {
            throw new ResourceNotFoundException("Email delivery record not found: " + deliveryId);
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
        if (inboundEmailEventRepository != null) {
            List<SupportInboundEmailEventEntity> events = inboundEmailEventRepository
                    .findTop100ByTicketReferenceIgnoreCaseAndProcessingStatusOrderByReceivedAtAscIdAsc(
                            ticketReference, "COMPLETED");
            if (!events.isEmpty()) {
                List<String> messageIds = events.stream().map(SupportInboundEmailEventEntity::getMessageId).toList();
                return EmailThreadCorrelationDto.builder()
                        .ticketReference(ticketReference)
                        .rootMessageId(messageIds.getFirst())
                        .lastInboundMessageId(messageIds.getLast())
                        .tokenizedAddress("support+" + ticketReference + "@hirrapp.com")
                        .messageIdHistory(new CopyOnWriteArrayList<>(messageIds))
                        .build();
            }
            return EmailThreadCorrelationDto.builder().ticketReference(ticketReference)
                    .tokenizedAddress("support+" + ticketReference + "@hirrapp.com")
                    .messageIdHistory(new CopyOnWriteArrayList<>()).build();
        }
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
            String persistedTicketRef = findPersistedTicketReference(inReplyTo);
            if (persistedTicketRef != null) return persistedTicketRef;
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
                String persistedTicketRef = findPersistedTicketReference(part);
                if (persistedTicketRef != null) return persistedTicketRef;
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
        if (inboundEmailEventRepository != null) {
            return (messageId != null && inboundEmailEventRepository.existsByMessageId(messageId.trim()))
                    || (providerEventId != null && !providerEventId.isBlank()
                    && inboundEmailEventRepository.existsByProviderEventId(providerEventId.trim()));
        }
        if (messageId != null && processedMessageIds.contains(messageId.trim())) {
            return true;
        }
        if (providerEventId != null && processedProviderEventIds.contains(providerEventId.trim())) {
            return true;
        }
        return false;
    }

    private SupportInboundEmailEventEntity claimInboundEmail(InboundEmailRequest request, String messageId,
            String providerEventId) {
        if (messageId.length() > 998 || (providerEventId != null && providerEventId.length() > 255)) {
            throw new BadRequestException("Inbound email idempotency identifier exceeds the supported length");
        }
        SupportInboundEmailEventEntity event = new SupportInboundEmailEventEntity();
        event.setMessageId(messageId);
        event.setProviderEventId(providerEventId == null || providerEventId.isBlank() ? null : providerEventId);
        event.setProcessingStatus("PROCESSING");
        event.setReceivedAt(request.getReceivedAt() != null ? request.getReceivedAt() : Instant.now());

        PostgresIdempotentInsert.InsertResult insert = postgresIdempotentInsert != null
                ? postgresIdempotentInsert.supportInboundEmail(event) : null;
        if (insert != null && insert.handled()) {
            if (insert.insertedId().isEmpty()) return null;
            return inboundEmailEventRepository.findById(insert.insertedId().getAsLong())
                    .orElseThrow(() -> new IllegalStateException("Claimed inbound email event could not be reloaded"));
        }
        return inboundEmailEventRepository.saveAndFlush(event);
    }

    private void completeInboundEmail(SupportInboundEmailEventEntity event, String ticketReference) {
        if (event == null) return;
        event.setTicketReference(ticketReference);
        event.setProcessingStatus("COMPLETED");
        event.setProcessedAt(Instant.now());
        inboundEmailEventRepository.save(event);
    }

    private InboundEmailResultDto duplicateInboundResult(String messageId) {
        return InboundEmailResultDto.builder()
                .status("DUPLICATE_IGNORED")
                .messageId(messageId)
                .isNewTicket(false)
                .description("Duplicate message or provider event already processed")
                .processedAt(Instant.now())
                .build();
    }

    private String findPersistedTicketReference(String messageId) {
        if (inboundEmailEventRepository == null || messageId == null || messageId.isBlank()) return null;
        return inboundEmailEventRepository.findByMessageIdIgnoreCase(messageId.trim())
                .filter(event -> "COMPLETED".equals(event.getProcessingStatus()))
                .map(SupportInboundEmailEventEntity::getTicketReference).orElse(null);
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
