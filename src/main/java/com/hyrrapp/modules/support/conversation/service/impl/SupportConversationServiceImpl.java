package com.hyrrapp.modules.support.conversation.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportConversationEntity;
import com.hyrrapp.modules.support.conversation.persistence.entity.SupportMessageEntity;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportConversationRepository;
import com.hyrrapp.modules.support.conversation.persistence.repository.SupportMessageRepository;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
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
    private final SupportConversationRepository conversationRepository;
    private final SupportMessageRepository messageRepository;
    private com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService;

    private final Map<String, SupportConversationDto> conversationsByRef = new ConcurrentHashMap<>();
    private final Map<String, List<SupportMessageDto>> messagesByConvId = new ConcurrentHashMap<>();
    private final AtomicLong convSeq = new AtomicLong(100);
    private final AtomicLong msgSeq = new AtomicLong(200);

    @Autowired
    public SupportConversationServiceImpl(
            ObjectMapper objectMapper,
            @Lazy SupportTicketService supportTicketService,
            @Lazy TicketHistoryService ticketHistoryService,
            SupportConversationRepository conversationRepository,
            SupportMessageRepository messageRepository) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.ticketHistoryService = ticketHistoryService;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    public SupportConversationServiceImpl(ObjectMapper objectMapper,
            SupportTicketService supportTicketService, TicketHistoryService ticketHistoryService) {
        this(objectMapper, supportTicketService, ticketHistoryService, null, null);
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setSlaBreachDetectionService(@org.springframework.context.annotation.Lazy com.hyrrapp.modules.support.sla.deadline.service.SlaBreachDetectionService slaBreachDetectionService) {
        this.slaBreachDetectionService = slaBreachDetectionService;
    }

    @PostConstruct
    public void init() {
        if (conversationRepository != null || messageRepository != null) return;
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

    private SupportConversationDto toDto(SupportConversationEntity entity) {
        return new SupportConversationDto(entity.getId(), entity.getConversationId(), entity.getTicketReference(), entity.getStatus(),
                entity.getCompanyId(), entity.getMessageCount(), entity.getLastMessageAt(), entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getVersion());
    }

    private SupportMessageDto toDto(SupportMessageEntity entity) {
        return new SupportMessageDto(entity.getId(), entity.getMessageId(), entity.getConversation().getConversationId(),
                entity.getTicketReference(), entity.getSenderUserId(), entity.getSenderEmail(), entity.getSenderName(),
                entity.getSenderRole(), entity.getSenderType(), entity.getContent(), entity.getVisibility(), entity.getCompanyId(),
                entity.isEdited(), entity.getEditedAt(), entity.getClientIdempotencyKey(), entity.getCreatedAt(),
                entity.getUpdatedAt(), entity.getVersion());
    }

    private SupportConversationDto persistConversation(SupportConversationDto dto) {
        if (conversationRepository == null) return dto;
        SupportConversationEntity entity = conversationRepository.findByTicketReferenceIgnoreCase(dto.getTicketReference())
                .orElseGet(SupportConversationEntity::new);
        entity.setConversationId(dto.getConversationId());
        entity.setTicketReference(dto.getTicketReference());
        entity.setStatus(dto.getStatus());
        entity.setCompanyId(dto.getCompanyId());
        entity.setMessageCount(dto.getMessageCount());
        entity.setLastMessageAt(dto.getLastMessageAt());
        entity.setCreatedAt(dto.getCreatedAt());
        entity.setUpdatedAt(dto.getUpdatedAt());
        SupportConversationEntity saved = conversationRepository.save(entity);
        return toDto(saved);
    }

    private SupportMessageDto persistMessage(SupportMessageDto dto, SupportConversationEntity conversation) {
        if (messageRepository == null) return dto;
        SupportMessageEntity entity = new SupportMessageEntity();
        entity.setMessageId(dto.getMessageId());
        entity.setConversation(conversation);
        entity.setTicketReference(dto.getTicketReference());
        entity.setSenderUserId(dto.getSenderUserId());
        entity.setSenderEmail(dto.getSenderEmail());
        entity.setSenderName(dto.getSenderName());
        entity.setSenderRole(dto.getSenderRole());
        entity.setSenderType(dto.getSenderType());
        entity.setContent(dto.getContent());
        entity.setVisibility(dto.getVisibility());
        entity.setCompanyId(dto.getCompanyId());
        entity.setEdited(dto.isEdited());
        entity.setEditedAt(dto.getEditedAt());
        entity.setClientIdempotencyKey(dto.getClientIdempotencyKey());
        entity.setCreatedAt(dto.getCreatedAt());
        entity.setUpdatedAt(dto.getUpdatedAt());
        return toDto(messageRepository.save(entity));
    }

    @Override
    @Transactional
    public SupportConversationDto getOrCreateConversationForTicket(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        TicketDto ticket = validateTicketAndAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        String normRef = ticket.getPublicReference().trim().toUpperCase(Locale.ROOT);

        if (conversationRepository != null) {
            return conversationRepository.findByTicketReferenceIgnoreCase(normRef).map(this::toDto).orElseGet(() -> {
                Instant now = Instant.now();
                SupportConversationEntity entity = new SupportConversationEntity();
                entity.setConversationId("CONV-" + normRef);
                entity.setTicketReference(normRef);
                entity.setStatus("ACTIVE");
                entity.setCompanyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL");
                entity.setMessageCount(0);
                entity.setCreatedAt(now);
                entity.setUpdatedAt(now);
                return toDto(conversationRepository.save(entity));
            });
        }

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
    @Transactional
    public SupportConversationDto getConversationByReference(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        return getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
    }

    @Override
    @Transactional
    public SupportMessagePageResponse getConversationMessages(String ticketReference, int page, int size, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope) {
        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        int safeSize = Math.max(1, Math.min(100, size));
        int safePage = Math.max(0, page);
        if (messageRepository != null) {
            List<SupportMessageDto> pageItems = messageRepository
                    .findByConversation_ConversationIdAndVisibilityOrderByCreatedAtAscIdAsc(
                            conv.getConversationId(), "PUBLIC", PageRequest.of(safePage, safeSize))
                    .stream().map(this::toDto).toList();
            long total = messageRepository.countByConversation_ConversationIdAndVisibility(conv.getConversationId(), "PUBLIC");
            int totalPages = total == 0 ? 1 : (int) Math.ceil((double) total / safeSize);
            return new SupportMessagePageResponse(conv.getConversationId(), conv.getTicketReference(), pageItems,
                    safePage, safeSize, (int) Math.min(Integer.MAX_VALUE, total), totalPages,
                    (long) (safePage + 1) * safeSize < total, safePage > 0);
        }
        List<SupportMessageDto> allMessages = messagesByConvId.getOrDefault(conv.getConversationId(), Collections.emptyList());

        // Strictly customer-visible PUBLIC messages, deterministic chronological ordering (createdAt ASC, id ASC)
        List<SupportMessageDto> publicMessages = allMessages.stream()
                .filter(m -> "PUBLIC".equalsIgnoreCase(m.getVisibility()))
                .sorted(Comparator.comparing(SupportMessageDto::getCreatedAt)
                        .thenComparing(SupportMessageDto::getId))
                .collect(Collectors.toList());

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
    @Transactional
    public synchronized SupportMessageDto postMessage(String ticketReference, CreateSupportMessageRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, boolean isSupportStaff, String companyScope) {
        if (request == null || request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }
        if (request.getContent().length() > 5000) {
            throw new BadRequestException("Message content exceeds maximum allowed limit of 5000 characters");
        }

        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);
        SupportConversationEntity storedConversation = conversationRepository != null
                ? conversationRepository.findByTicketReferenceForUpdate(conv.getTicketReference()).orElseThrow()
                : null;
        List<SupportMessageDto> list = messageRepository == null
                ? messagesByConvId.computeIfAbsent(conv.getConversationId(), k -> new CopyOnWriteArrayList<>())
                : Collections.emptyList();

        // Idempotency check
        if (request.getClientIdempotencyKey() != null && !request.getClientIdempotencyKey().isBlank()) {
            if (messageRepository != null) {
                SupportMessageDto existing = messageRepository
                        .findByConversation_ConversationIdAndClientIdempotencyKey(conv.getConversationId(), request.getClientIdempotencyKey())
                        .map(this::toDto).orElse(null);
                if (existing != null) return existing;
            }
            if (messageRepository == null) {
            for (SupportMessageDto existing : list) {
                if (request.getClientIdempotencyKey().equals(existing.getClientIdempotencyKey())) {
                    return existing;
                }
            }
            }
        }

        String senderType = isSupportStaff ? "AGENT" : "CUSTOMER";
        String msgId = "MSG-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();

        SupportMessageDto newMessage = new SupportMessageDto(
                null,
                msgId,
                conv.getConversationId(),
                conv.getTicketReference(),
                callerUserId,
                callerEmail,
                callerName != null && !callerName.isBlank() ? callerName : "User #" + callerUserId,
                callerRole != null && !callerRole.isBlank() ? callerRole : "ROLE_USER",
                senderType,
                request.getContent().trim(),
                "PUBLIC",
                conv.getCompanyId(),
                false,
                null,
                request.getClientIdempotencyKey(),
                Instant.now(), Instant.now(), null
        );

        if (messageRepository != null) {
            newMessage = persistMessage(newMessage, storedConversation);
        } else {
            newMessage.setId(msgSeq.incrementAndGet());
            newMessage.setVersion(1L);
            list.add(newMessage);
        }

        // Update conversation metadata
        conv.setMessageCount(conv.getMessageCount() + 1);
        conv.setLastMessageAt(newMessage.getCreatedAt());
        conv.setUpdatedAt(newMessage.getUpdatedAt());
        conv.setVersion(conv.getVersion() != null ? conv.getVersion() + 1 : 1L);
        if (conversationRepository != null) persistConversation(conv);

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
    @Transactional
    public synchronized SupportMessageDto editMessage(String ticketReference, String messageId, String newContent, Long callerUserId, boolean isSupportStaff) {
        if (newContent == null || newContent.trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }
        if (newContent.length() > 5000) {
            throw new BadRequestException("Message content exceeds 5000 characters");
        }

        SupportConversationDto conv = getOrCreateConversationForTicket(ticketReference, callerUserId, null, isSupportStaff, null);
        if (messageRepository != null) {
            conversationRepository.findByTicketReferenceForUpdate(conv.getTicketReference()).orElseThrow();
            SupportMessageEntity entity = messageRepository
                    .findByConversation_ConversationIdAndMessageIdIgnoreCase(conv.getConversationId(), messageId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException("SupportMessage", "messageId", messageId));
            if (!Objects.equals(entity.getSenderUserId(), callerUserId)) {
                throw new AccessDeniedException("You are not authorized to edit this message");
            }
            String previousContent = entity.getContent();
            Instant now = Instant.now();
            entity.setContent(newContent.trim());
            entity.setEdited(true);
            entity.setEditedAt(now);
            entity.setUpdatedAt(now);
            SupportMessageDto updated = toDto(messageRepository.save(entity));
            recordMessageEditAudit(ticketReference, messageId, previousContent, updated.getContent(), callerUserId,
                    entity.getSenderEmail(), isSupportStaff, now);
            return updated;
        }
        List<SupportMessageDto> list = messagesByConvId.get(conv.getConversationId());
        if (list == null || list.isEmpty()) {
            throw new ResourceNotFoundException("SupportMessage", "messageId", messageId);
        }

        for (SupportMessageDto msg : list) {
            if (msg.getMessageId().equalsIgnoreCase(messageId.trim())) {
                // Only original author can edit
                if (!Objects.equals(msg.getSenderUserId(), callerUserId)) {
                    throw new AccessDeniedException("You are not authorized to edit this message");
                }
                String previousContent = msg.getContent();
                msg.setContent(newContent.trim());
                msg.setEdited(true);
                msg.setEditedAt(Instant.now());
                msg.setUpdatedAt(Instant.now());
                msg.setVersion(msg.getVersion() != null ? msg.getVersion() + 1 : 1L);
                recordMessageEditAudit(ticketReference, messageId, previousContent, msg.getContent(), callerUserId,
                        msg.getSenderEmail(), isSupportStaff, msg.getEditedAt());
                return msg;
            }
        }

        throw new ResourceNotFoundException("SupportMessage", "messageId", messageId);
    }

    private void recordMessageEditAudit(String ticketReference, String messageId, String previousContent,
            String updatedContent, Long actorUserId, String actorEmail, boolean isSupportStaff, Instant editedAt) {
        if (ticketHistoryService == null) {
            throw new IllegalStateException("Ticket history is required to audit support message edits");
        }
        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference.trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", ticketReference));
        ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                .ticketId(ticket.getId())
                .publicReference(ticket.getPublicReference())
                .activityType("CONVERSATION_MESSAGE_EDITED")
                .summary("Support conversation message edited")
                .description("Message " + messageId.trim() + " was edited; content is omitted from the audit record.")
                .fieldName("conversation_message_content")
                .previousValue("sha256:" + sha256(previousContent))
                .newValue("sha256:" + sha256(updatedContent))
                .actorUserId(actorUserId)
                .actorEmail(actorEmail)
                .actorType(isSupportStaff ? "SUPPORT_STAFF" : "CUSTOMER")
                .visibility("INTERNAL_ONLY")
                .createdAt(editedAt)
                .build());
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is unavailable", ex);
        }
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
