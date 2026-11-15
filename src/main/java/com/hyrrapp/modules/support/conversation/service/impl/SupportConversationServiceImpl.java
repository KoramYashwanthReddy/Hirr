package com.hyrrapp.modules.support.conversation.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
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
import java.util.stream.Collectors;

@Service
public class SupportConversationServiceImpl implements SupportConversationService {

    private static final Logger log = LoggerFactory.getLogger(SupportConversationServiceImpl.class);

    private final ObjectMapper objectMapper;
    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;
    private com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService;

    private final Map<String, SupportConversationDto> conversationsByRef = new ConcurrentHashMap<>();
    private final Map<String, List<SupportMessageDto>> messagesByConvId = new ConcurrentHashMap<>();
    private final AtomicLong convSeq = new AtomicLong(100);
    private final AtomicLong msgSeq = new AtomicLong(200);

    public SupportConversationServiceImpl(
            ObjectMapper objectMapper,
            @Lazy SupportTicketService supportTicketService,
            @Lazy TicketHistoryService ticketHistoryService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.ticketHistoryService = ticketHistoryService;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setSlaBreachDetectionService(@org.springframework.context.annotation.Lazy com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService) {
        this.slaBreachDetectionService = slaBreachDetectionService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-conversation-message-lifecycle-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("seedConversations")) {
                        for (JsonNode convNode : root.get("seedConversations")) {
                            String convId = convNode.get("conversationId").asText();
                            String ticketRef = convNode.get("ticketReference").asText();
                            String status = convNode.has("status") ? convNode.get("status").asText() : "ACTIVE";
                            String companyId = convNode.has("companyId") ? convNode.get("companyId").asText() : "GLOBAL";

                            SupportConversationDto convDto = new SupportConversationDto(
                                    convSeq.incrementAndGet(),
                                    convId,
                                    ticketRef,
                                    status,
                                    companyId,
                                    0,
                                    Instant.now(),
                                    Instant.now(),
                                    Instant.now(),
                                    1L
                            );

                            List<SupportMessageDto> msgList = new CopyOnWriteArrayList<>();
                            if (convNode.has("messages")) {
                                for (JsonNode msgNode : convNode.get("messages")) {
                                    SupportMessageDto msg = new SupportMessageDto(
                                            msgSeq.incrementAndGet(),
                                            msgNode.get("messageId").asText(),
                                            convId,
                                            ticketRef,
                                            msgNode.get("senderUserId").asLong(),
                                            msgNode.get("senderEmail").asText(),
                                            msgNode.get("senderName").asText(),
                                            msgNode.get("senderRole").asText(),
                                            msgNode.get("senderType").asText(),
                                            msgNode.get("content").asText(),
                                            "PUBLIC",
                                            companyId,
                                            msgNode.has("isEdited") && msgNode.get("isEdited").asBoolean(),
                                            null,
                                            null,
                                            Instant.now(),
                                            Instant.now(),
                                            1L
                                    );
                                    msgList.add(msg);
                                }
                            }
                            convDto.setMessageCount(msgList.size());
                            conversationsByRef.put(ticketRef.toUpperCase(), convDto);
                            messagesByConvId.put(convId, msgList);
                        }
                    }
                }
            }
            log.info("Initialized SupportConversationService with {} seed conversations", conversationsByRef.size());
        } catch (Exception e) {
            log.error("Failed to load support conversation catalog", e);
        }
    }

    @Override
    public SupportConversationDto getOrCreateConversationForTicket(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        TicketDto ticket = validateTicketAndAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        String normRef = ticket.getPublicReference().toUpperCase();

        return conversationsByRef.computeIfAbsent(normRef, ref -> {
            String convId = "CONV-" + ref;
            SupportConversationDto newConv = new SupportConversationDto(
                    convSeq.incrementAndGet(),
                    convId,
                    ref,
                    "ACTIVE",
                    ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL",
                    0,
                    Instant.now(),
                    Instant.now(),
                    Instant.now(),
                    1L
            );
            messagesByConvId.put(convId, new CopyOnWriteArrayList<>());
            return newConv;
        });
    }

    @Override
    public SupportConversationDto getConversationByReference(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        return getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
    }

    @Override
    public SupportMessagePageResponse getConversationMessages(String ticketReference, int page, int size, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        List<SupportMessageDto> allMessages = messagesByConvId.getOrDefault(conv.getConversationId(), Collections.emptyList());

        // Strictly customer-visible PUBLIC messages, deterministic chronological ordering (createdAt ASC, id ASC)
        List<SupportMessageDto> publicMessages = allMessages.stream()
                .filter(m -> "PUBLIC".equalsIgnoreCase(m.getVisibility()))
                .sorted(Comparator.comparing(SupportMessageDto::getCreatedAt)
                        .thenComparing(SupportMessageDto::getId))
                .collect(Collectors.toList());

        int safeSize = Math.max(1, Math.min(100, size));
        int safePage = Math.max(0, page);
        int total = publicMessages.size();
        int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / safeSize);

        int fromIndex = Math.min(safePage * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);
        List<SupportMessageDto> pageItems = publicMessages.subList(fromIndex, toIndex);

        return new SupportMessagePageResponse(
                conv.getConversationId(),
                conv.getTicketReference(),
                pageItems,
                safePage,
                safeSize,
                total,
                totalPages,
                toIndex < total,
                safePage > 0
        );
    }

    @Override
    public synchronized SupportMessageDto postMessage(String ticketReference, CreateSupportMessageRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, boolean isSupportStaff, String companyScope) {
        if (request == null || request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }
        if (request.getContent().length() > 5000) {
            throw new BadRequestException("Message content exceeds maximum allowed limit of 5000 characters");
        }

        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        List<SupportMessageDto> list = messagesByConvId.computeIfAbsent(conv.getConversationId(), k -> new CopyOnWriteArrayList<>());

        // Idempotency check
        if (request.getClientIdempotencyKey() != null && !request.getClientIdempotencyKey().isBlank()) {
            for (SupportMessageDto existing : list) {
                if (request.getClientIdempotencyKey().equals(existing.getClientIdempotencyKey())) {
                    return existing;
                }
            }
        }

        String senderType = isSupportStaff ? "AGENT" : "CUSTOMER";
        String msgId = "MSG-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        SupportMessageDto newMessage = new SupportMessageDto(
                msgSeq.incrementAndGet(),
                msgId,
                conv.getConversationId(),
                conv.getTicketReference(),
                callerUserId,
                callerEmail != null ? callerEmail : "user@hirrapp.com",
                callerName != null && !callerName.isBlank() ? callerName : "User #" + callerUserId,
                callerRole != null && !callerRole.isBlank() ? callerRole : "ROLE_USER",
                senderType,
                request.getContent().trim(),
                "PUBLIC",
                conv.getCompanyId(),
                false,
                null,
                request.getClientIdempotencyKey(),
                Instant.now(),
                Instant.now(),
                1L
        );

        list.add(newMessage);

        // Update conversation metadata
        conv.setMessageCount(list.size());
        conv.setLastMessageAt(Instant.now());
        conv.setUpdatedAt(Instant.now());
        conv.setVersion(conv.getVersion() != null ? conv.getVersion() + 1 : 1L);

        // Timeline Audit History Integration (Module 25)
        try {
            if (ticketHistoryService != null) {
                String activityType = isSupportStaff ? "AGENT_REPLY_SENT" : "CUSTOMER_MESSAGE_SENT";
                String summary = isSupportStaff
                        ? "Support agent " + callerName + " sent a message to the customer"
                        : "Customer sent a message on ticket " + ticketReference;

                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .publicReference(ticketReference)
                        .activityType(activityType)
                        .summary(summary)
                        .description(request.getContent().trim())
                        .visibility("CUSTOMER_VISIBLE")
                        .actorUserId(callerUserId)
                        .actorEmail(callerEmail)
                        .actorDisplayName(callerName)
                        .actorType(isSupportStaff ? "SUPPORT_STAFF" : "CUSTOMER")
                        .createdAt(Instant.now())
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to record conversation activity timeline event", e);
        }

        // Module 48: First-Response SLA Evaluation Integration
        if (isSupportStaff && slaBreachDetectionService != null) {
            try {
                slaBreachDetectionService.onQualifyingFirstResponseRecorded(ticketReference, Instant.now(), "AGENT", callerEmail);
            } catch (Exception e) {
                log.warn("Failed to notify SLA breach detection service of qualifying first response", e);
            }
        }

        return newMessage;
    }

    @Override
    public synchronized SupportMessageDto editMessage(String ticketReference, String messageId, String newContent, Long callerUserId, boolean isSupportStaff) {
        if (newContent == null || newContent.trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }
        if (newContent.length() > 5000) {
            throw new BadRequestException("Message content exceeds 5000 characters");
        }

        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, null, isSupportStaff, null);
        List<SupportMessageDto> list = messagesByConvId.get(conv.getConversationId());
        if (list == null || list.isEmpty()) {
            throw new ResourceNotFoundException("SupportMessage", "messageId", messageId);
        }

        for (SupportMessageDto msg : list) {
            if (msg.getMessageId().equalsIgnoreCase(messageId.trim())) {
                // Only original author can edit
                if (!msg.getSenderUserId().equals(callerUserId)) {
                    throw new AccessDeniedException("You are not authorized to edit this message");
                }
                msg.setContent(newContent.trim());
                msg.setEdited(true);
                msg.setEditedAt(Instant.now());
                msg.setUpdatedAt(Instant.now());
                msg.setVersion(msg.getVersion() != null ? msg.getVersion() + 1 : 1L);
                return msg;
            }
        }

        throw new ResourceNotFoundException("SupportMessage", "messageId", messageId);
    }

    private TicketDto validateTicketAndAccess(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }

        String normRef = ticketReference.trim().toUpperCase();
        TicketDto ticket = supportTicketService.findTicketByReference(normRef)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", ticketReference));

        // Anti-IDOR Authorization Check:
        boolean isOwner = (callerUserId != null && callerUserId.equals(ticket.getRequesterUserId()))
                || (callerEmail != null && callerEmail.equalsIgnoreCase(ticket.getRequesterEmail()));

        boolean hasScope = false;
        if (isSupportStaff) {
            if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                hasScope = true;
            } else if (ticket.getCompanyId() != null && companyScope.equalsIgnoreCase(ticket.getCompanyId())) {
                hasScope = true;
            }
        }

        if (!isOwner && !hasScope) {
            log.warn("Blocked unauthorized conversation access for ticket {} by user {}", ticketReference, callerUserId);
            // ResourceNotFoundException prevents enumerating ticket references across tenants
            throw new ResourceNotFoundException("SupportTicket", "reference", ticketReference);
        }

        return ticket;
    }
}
