package com.hyrrapp.modules.support.chat.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.chat.dto.*;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatMessageEntity;
import com.hyrrapp.modules.support.chat.persistence.entity.SupportChatSessionEntity;
import com.hyrrapp.modules.support.chat.persistence.repository.SupportChatMessageRepository;
import com.hyrrapp.modules.support.chat.persistence.repository.SupportChatSessionRepository;
import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.dto.AgentAvailabilityDto;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class SupportChatServiceImpl implements SupportChatService {

    private static final Logger log = LoggerFactory.getLogger(SupportChatServiceImpl.class);

    private final SupportTicketService supportTicketService;
    private final SupportConversationService supportConversationService;
    private final TicketHistoryService ticketHistoryService;
    private final AgentAvailabilityService agentAvailabilityService;
    private final SimpMessagingTemplate messagingTemplate;
    private final SupportChatSessionRepository sessionRepository;
    private final SupportChatMessageRepository messageRepository;
    private final UserRepository userRepository;
    @Value("${support.chat.availability.average-seconds-per-session:90}")
    private int averageSecondsPerSession = 90;

    // Concurrent in-memory stores
    private final Map<String, ChatSessionDto> sessionsById = new ConcurrentHashMap<>();
    private final Map<String, List<ChatMessageDto>> messagesBySessionId = new ConcurrentHashMap<>();
    private final Set<String> processedMessageIdempotencyKeys = ConcurrentHashMap.newKeySet();


    @Autowired
    public SupportChatServiceImpl(
            @Lazy SupportTicketService supportTicketService,
            @Lazy SupportConversationService supportConversationService,
            @Lazy TicketHistoryService ticketHistoryService,
            @Lazy AgentAvailabilityService agentAvailabilityService,
            @Autowired(required = false) @Lazy SimpMessagingTemplate messagingTemplate,
            SupportChatSessionRepository sessionRepository,
            SupportChatMessageRepository messageRepository,
            UserRepository userRepository) {
        this.supportTicketService = supportTicketService;
        this.supportConversationService = supportConversationService;
        this.ticketHistoryService = ticketHistoryService;
        this.agentAvailabilityService = agentAvailabilityService;
        this.messagingTemplate = messagingTemplate;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
    }

    /** Compatibility constructor for isolated unit tests; production wiring always uses repositories. */
    public SupportChatServiceImpl(SupportTicketService ticketService, SupportConversationService conversationService,
            TicketHistoryService historyService, AgentAvailabilityService availabilityService,
            SimpMessagingTemplate messagingTemplate) {
        this(ticketService, conversationService, historyService, availabilityService, messagingTemplate, null, null, null);
    }

    public SupportChatServiceImpl(SupportTicketService ticketService, SupportConversationService conversationService,
            TicketHistoryService historyService, AgentAvailabilityService availabilityService,
            SimpMessagingTemplate messagingTemplate, SupportChatSessionRepository sessionRepository,
            SupportChatMessageRepository messageRepository) {
        this(ticketService, conversationService, historyService, availabilityService, messagingTemplate,
                sessionRepository, messageRepository, null);
    }

    private ChatSessionDto loadSession(String sessionId) {
        if (sessionRepository != null) {
            return sessionRepository.findBySessionId(sessionId).map(this::toDto).orElse(null);
        }
        return sessionsById.get(sessionId);
    }

    private ChatSessionDto lockSession(String sessionId) {
        if (sessionRepository != null) return sessionRepository.findBySessionIdForUpdate(sessionId).map(this::toDto).orElse(null);
        return sessionsById.get(sessionId);
    }

    private void persistSession(ChatSessionDto dto) {
        if (sessionRepository == null || dto == null) return;
        SupportChatSessionEntity entity = sessionRepository.findBySessionId(dto.getSessionId()).orElseGet(SupportChatSessionEntity::new);
        entity.setSessionId(dto.getSessionId()); entity.setCustomerId(dto.getCustomerId()); entity.setCustomerEmail(dto.getCustomerEmail());
        entity.setCustomerName(dto.getCustomerName()); entity.setCompanyId(dto.getCompanyId()); entity.setAssignedAgentId(dto.getAssignedAgentId());
        entity.setAssignedAgentEmail(dto.getAssignedAgentEmail()); entity.setAssignedAgentName(dto.getAssignedAgentName());
        entity.setQueueId(dto.getQueueId()); entity.setQueueName(dto.getQueueName()); entity.setStatus(dto.getStatus());
        entity.setSubject(dto.getSubject()); entity.setInitialMessage(dto.getInitialMessage()); entity.setMessageCount(dto.getMessageCount());
        entity.setCreatedAt(dto.getCreatedAt()); entity.setUpdatedAt(dto.getUpdatedAt()); entity.setStartedAt(dto.getStartedAt());
        entity.setLastActivityAt(dto.getLastActivityAt()); entity.setEndedAt(dto.getEndedAt()); entity.setEndReason(dto.getEndReason());
        entity.setConvertedTicketReference(dto.getConvertedTicketReference()); entity.setConvertedAt(dto.getConvertedAt());
        entity.setClientIdempotencyKey(dto.getClientIdempotencyKey());
        sessionRepository.save(entity);
    }

    private ChatSessionDto toDto(SupportChatSessionEntity e) {
        return ChatSessionDto.builder().sessionId(e.getSessionId()).customerId(e.getCustomerId()).customerEmail(e.getCustomerEmail())
                .customerName(e.getCustomerName()).companyId(e.getCompanyId()).assignedAgentId(e.getAssignedAgentId())
                .assignedAgentEmail(e.getAssignedAgentEmail()).assignedAgentName(e.getAssignedAgentName()).queueId(e.getQueueId())
                .queueName(e.getQueueName()).status(e.getStatus()).subject(e.getSubject()).initialMessage(e.getInitialMessage())
                .messageCount(e.getMessageCount()).createdAt(e.getCreatedAt()).updatedAt(e.getUpdatedAt()).startedAt(e.getStartedAt())
                .lastActivityAt(e.getLastActivityAt()).endedAt(e.getEndedAt()).endReason(e.getEndReason())
                .convertedTicketReference(e.getConvertedTicketReference()).convertedAt(e.getConvertedAt())
                .clientIdempotencyKey(e.getClientIdempotencyKey()).build();
    }

    private ChatMessageDto toDto(SupportChatMessageEntity e) {
        return ChatMessageDto.builder().messageId(e.getMessageId()).sessionId(e.getSession().getSessionId())
                .senderUserId(e.getSenderUserId()).senderEmail(e.getSenderEmail()).senderName(e.getSenderName())
                .senderRole(e.getSenderRole()).senderType(e.getSenderType()).content(e.getContent())
                .deliveryStatus(e.getDeliveryStatus()).clientIdempotencyKey(e.getClientIdempotencyKey()).sentAt(e.getSentAt()).build();
    }

    private void persistMessage(ChatMessageDto dto) {
        if (messageRepository == null || dto == null) return;
        SupportChatSessionEntity session = sessionRepository.findBySessionId(dto.getSessionId()).orElseThrow();
        SupportChatMessageEntity entity = new SupportChatMessageEntity();
        entity.setMessageId(dto.getMessageId()); entity.setSession(session); entity.setSenderUserId(dto.getSenderUserId());
        entity.setSenderEmail(dto.getSenderEmail()); entity.setSenderName(dto.getSenderName()); entity.setSenderRole(dto.getSenderRole());
        entity.setSenderType(dto.getSenderType()); entity.setContent(dto.getContent()); entity.setDeliveryStatus(dto.getDeliveryStatus());
        entity.setClientIdempotencyKey(dto.getClientIdempotencyKey()); entity.setSentAt(dto.getSentAt());
        messageRepository.save(entity);
    }

    private void publishAfterCommit(String destination, Object payload) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { broadcastWebSocketMessage(destination, payload); }
            });
        } else broadcastWebSocketMessage(destination, payload);
    }

    @Override
    @Transactional
    public ChatSessionDto createSession(CreateChatSessionRequest request, Long customerId, String customerEmail, String customerName) {
        if (request == null || customerId == null || customerEmail == null || customerEmail.isBlank()) {
            throw new BadRequestException("Invalid chat session request");
        }
        if (userRepository != null) {
            User customer = userRepository.findByIdForUpdate(customerId)
                    .filter(User::isEnabled)
                    .orElseThrow(() -> new AccessDeniedException("An active customer account is required to start a chat session"));
            if (!customer.getEmail().equalsIgnoreCase(customerEmail.trim())) {
                throw new AccessDeniedException("Authenticated customer identity does not match the account");
            }
        }

        // Idempotency check
        if (request.getClientIdempotencyKey() != null && !request.getClientIdempotencyKey().isBlank()) {
            if (sessionRepository != null) {
                ChatSessionDto prior = sessionRepository.findByCustomerIdAndClientIdempotencyKey(customerId, request.getClientIdempotencyKey()).map(this::toDto).orElse(null);
                if (prior != null) return prior;
            }
            if (sessionRepository == null) for (ChatSessionDto s : sessionsById.values()) {
                if (request.getClientIdempotencyKey().equals(s.getClientIdempotencyKey())) {
                    return s;
                }
            }
        }

        // Concurrency limit check: max 2 active sessions per customer
        long activeCount = sessionRepository != null
                ? sessionRepository.countByCustomerIdAndStatusIn(customerId, List.of(ChatSessionStatus.WAITING, ChatSessionStatus.QUEUED, ChatSessionStatus.ASSIGNED, ChatSessionStatus.ACTIVE, ChatSessionStatus.WAITING_FOR_CUSTOMER, ChatSessionStatus.WAITING_FOR_AGENT))
                : sessionsById.values().stream()
                .filter(s -> Objects.equals(s.getCustomerId(), customerId))
                .filter(s -> !s.getStatus().isTerminal())
                .count();
        if (activeCount >= 2) {
            throw new BadRequestException("You already have active chat sessions. Please end existing sessions before starting a new chat.");
        }

        String sessionId = "CHAT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        String queueId = request.getQueueId() != null && !request.getQueueId().isBlank()
                ? request.getQueueId() : "QUEUE-GENERAL-SUPPORT";

        ChatSessionDto session = ChatSessionDto.builder()
                .sessionId(sessionId)
                .customerId(customerId)
                .customerEmail(customerEmail)
                .customerName(customerName != null ? customerName : "Customer #" + customerId)
                .companyId(request.getCompanyId() != null ? request.getCompanyId() : "GLOBAL")
                .queueId(queueId)
                .status(ChatSessionStatus.QUEUED)
                .subject(request.getSubject().trim())
                .initialMessage(request.getInitialMessage().trim())
                .messageCount(1)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .lastActivityAt(Instant.now())
                .clientIdempotencyKey(request.getClientIdempotencyKey())
                .build();

        sessionsById.put(sessionId, session);
        persistSession(session);

        // Record initial customer message
        String initialMsgId = "CMSG-" + UUID.randomUUID();
        ChatMessageDto initialMsg = ChatMessageDto.builder()
                .messageId(initialMsgId)
                .sessionId(sessionId)
                .senderUserId(customerId)
                .senderEmail(customerEmail)
                .senderName(session.getCustomerName())
                .senderRole("ROLE_USER")
                .senderType("CUSTOMER")
                .content(request.getInitialMessage().trim())
                .deliveryStatus("SENT")
                .sentAt(Instant.now())
                .build();

        List<ChatMessageDto> msgList = new CopyOnWriteArrayList<>();
        msgList.add(initialMsg);
        messagesBySessionId.put(sessionId, msgList);
        persistMessage(initialMsg);

        log.info("Created new chat session {} for customer {} in queue {}", sessionId, customerEmail, queueId);

        // Notify agents on queue topic
        publishAfterCommit("/topic/support.queue.chats", Map.of(
                "eventType", "NEW_QUEUED_CHAT",
                "sessionId", sessionId,
                "queueId", queueId,
                "subject", session.getSubject(),
                "customerName", session.getCustomerName(),
                "createdAt", session.getCreatedAt().toString()
        ));

        return session;
    }

    @Override
    @Transactional(readOnly = true)
    public ChatSessionDto getSession(String sessionId, Long callerUserId, boolean isStaff) {
        ChatSessionDto session = loadSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }

        requireParticipant(session, callerUserId, isStaff);

        return session;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireSessionParticipant(String sessionId, Long callerUserId, boolean isSupportStaff) {
        ChatSessionDto session = loadSession(sessionId);
        if (session == null) throw new ResourceNotFoundException("Chat session not found");
        requireParticipant(session, callerUserId, isSupportStaff);
    }

    private void requireParticipant(ChatSessionDto session, Long callerUserId, boolean isSupportStaff) {
        boolean customerOwner = !isSupportStaff && Objects.equals(session.getCustomerId(), callerUserId);
        boolean assignedAgent = isSupportStaff && Objects.equals(session.getAssignedAgentId(), callerUserId);
        if (callerUserId == null || (!customerOwner && !assignedAgent)) {
            throw new AccessDeniedException("Access denied: caller is not a participant in this chat session");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageDto> getSessionMessages(String sessionId, int page, int size, Long callerUserId, boolean isStaff) {
        ChatSessionDto session = getSession(sessionId, callerUserId, isStaff);
        if (messageRepository != null) {
            return messageRepository.findBySession_SessionIdOrderBySentAtAscIdAsc(session.getSessionId(),
                    PageRequest.of(Math.max(0, page), Math.max(1, Math.min(100, size)))).stream().map(this::toDto).toList();
        }
        List<ChatMessageDto> list = messagesBySessionId.getOrDefault(session.getSessionId(), Collections.emptyList());

        int safeSize = Math.max(1, Math.min(100, size));
        int safePage = Math.max(0, page);
        int total = list.size();

        int fromIndex = Math.min(safePage * safeSize, total);
        int toIndex = Math.min(fromIndex + safeSize, total);

        return list.subList(fromIndex, toIndex);
    }

    @Override
    @Transactional
    public ChatMessageDto postMessage(String sessionId, SendChatMessageRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, String senderType) {
        // Zero-mutation auditor guard
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot send chat messages");
        }

        if (request == null || request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Message content cannot be blank");
        }

        ChatSessionDto session = lockSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }

        boolean isStaff = "AGENT".equalsIgnoreCase(senderType) || isSupportRole(callerRole);
        if (isStaff && !isSupportRole(callerRole)) {
            throw new AccessDeniedException("A support role is required to send as an agent");
        }
        requireParticipant(session, callerUserId, isStaff);
        if (isStaff != Objects.equals(session.getAssignedAgentId(), callerUserId)) {
            throw new AccessDeniedException("Access denied: sender role does not match chat session participant");
        }

        // Terminal lifecycle check
        if (session.getStatus().isTerminal()) {
            throw new BadRequestException("Cannot post messages to a " + session.getStatus() + " chat session");
        }

        // Idempotency check
        if (request.getClientIdempotencyKey() != null && !request.getClientIdempotencyKey().isBlank()) {
            if (messageRepository != null) {
                ChatMessageDto existing = messageRepository.findBySession_SessionIdAndClientIdempotencyKey(sessionId, request.getClientIdempotencyKey()).map(this::toDto).orElse(null);
                if (existing != null) return existing;
            }
            if (sessionRepository == null && processedMessageIdempotencyKeys.contains(request.getClientIdempotencyKey())) {
                List<ChatMessageDto> existingList = messagesBySessionId.getOrDefault(sessionId, Collections.emptyList());
                return existingList.stream()
                        .filter(m -> request.getClientIdempotencyKey().equals(m.getClientIdempotencyKey()))
                        .findFirst()
                        .orElse(null);
            }
            if (sessionRepository == null) processedMessageIdempotencyKeys.add(request.getClientIdempotencyKey());
        }

        String msgId = "CMSG-" + UUID.randomUUID();
        ChatMessageDto message = ChatMessageDto.builder()
                .messageId(msgId)
                .sessionId(sessionId)
                .senderUserId(callerUserId)
                .senderEmail(callerEmail)
                .senderName(callerName != null && !callerName.isBlank() ? callerName : "User #" + callerUserId)
                .senderRole(callerRole != null ? callerRole : "ROLE_USER")
                .senderType(isStaff ? "AGENT" : "CUSTOMER")
                .content(request.getContent().trim())
                .deliveryStatus("SENT")
                .clientIdempotencyKey(request.getClientIdempotencyKey())
                .sentAt(Instant.now())
                .build();

        List<ChatMessageDto> msgList = messagesBySessionId.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>());
        msgList.add(message);
        persistMessage(message);

        // Update session state
        session.setMessageCount(session.getMessageCount() + 1);
        session.setLastActivityAt(Instant.now());
        session.setUpdatedAt(Instant.now());

        if (isStaff && session.getStatus() == ChatSessionStatus.WAITING_FOR_AGENT) {
            session.setStatus(ChatSessionStatus.WAITING_FOR_CUSTOMER);
        } else if (!isStaff && session.getStatus() == ChatSessionStatus.WAITING_FOR_CUSTOMER) {
            session.setStatus(ChatSessionStatus.WAITING_FOR_AGENT);
        }

        persistSession(session);

        // Broadcast to WebSocket subscribers of this session
        publishAfterCommit("/topic/chat." + sessionId, message);

        return message;
    }

    @Override
    @Transactional
    public ChatSessionDto acceptSession(String sessionId, Long agentUserId, String agentEmail, String agentName, String agentRole) {
        // Zero-mutation auditor guard
        if (agentRole != null && (agentRole.contains("AUDITOR") || agentRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot accept chat sessions");
        }
        if (agentUserId == null || agentEmail == null || agentEmail.isBlank() || !isSupportRole(agentRole)) {
            throw new AccessDeniedException("A support agent identity is required to accept a chat session");
        }

        ChatSessionDto session = lockSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }

        // Concurrency safeguard
        synchronized (session) {
            if (session.getStatus() != ChatSessionStatus.QUEUED && session.getStatus() != ChatSessionStatus.WAITING) {
                if (Objects.equals(session.getAssignedAgentId(), agentUserId)) {
                    return session; // Re-accepting own session idempotent
                }
                throw new BadRequestException("Session " + sessionId + " is already assigned to another agent or has ended.");
            }

            session.setAssignedAgentId(agentUserId);
            session.setAssignedAgentEmail(agentEmail);
            session.setAssignedAgentName(agentName != null ? agentName : "Support Agent #" + agentUserId);
            session.setStatus(ChatSessionStatus.ACTIVE);
            session.setStartedAt(Instant.now());
            session.setUpdatedAt(Instant.now());
            session.setLastActivityAt(Instant.now());
        }

        // System joined message
        String joinNotice = session.getAssignedAgentName() + " has joined the support session.";
        ChatMessageDto systemMsg = ChatMessageDto.builder()
                .messageId("CMSG-" + UUID.randomUUID())
                .sessionId(sessionId)
                .senderUserId(0L)
                .senderEmail("system@hyrrapp.com")
                .senderName("System")
                .senderRole("ROLE_SYSTEM")
                .senderType("SYSTEM")
                .content(joinNotice)
                .deliveryStatus("DELIVERED")
                .sentAt(Instant.now())
                .build();

        messagesBySessionId.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>()).add(systemMsg);
        persistMessage(systemMsg);
        session.setMessageCount(session.getMessageCount() + 1);
        persistSession(session);

        log.info("Agent {} accepted chat session {}", agentEmail, sessionId);

        // Broadcast to session and queue
        publishAfterCommit("/topic/chat." + sessionId, systemMsg);
        publishAfterCommit("/topic/support.queue.chats", Map.of(
                "eventType", "SESSION_ACCEPTED",
                "sessionId", sessionId,
                "agentEmail", agentEmail
        ));

        return session;
    }

    @Override
    @Transactional
    public ChatSessionDto transferSession(String sessionId, TransferChatSessionRequest request, Long callerUserId, String callerRole) {
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot transfer chat sessions");
        }
        if (callerUserId == null || !isSupportRole(callerRole)) {
            throw new AccessDeniedException("A support agent identity is required to transfer a chat session");
        }

        ChatSessionDto session = lockSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }
        if (!Objects.equals(session.getAssignedAgentId(), callerUserId)) {
            throw new AccessDeniedException("Only the assigned agent can transfer this chat session");
        }

        if (session.getStatus().isTerminal()) {
            throw new BadRequestException("Cannot transfer a terminal chat session");
        }

        session.setQueueId(request.getTargetQueueId());
        session.setAssignedAgentId(request.getTargetAgentId());
        session.setStatus(request.getTargetAgentId() != null ? ChatSessionStatus.ASSIGNED : ChatSessionStatus.QUEUED);
        session.setUpdatedAt(Instant.now());

        String transferNotice = "Session transferred to " + request.getTargetQueueId() + (request.getTransferReason() != null ? ": " + request.getTransferReason() : "");
        ChatMessageDto transferMsg = ChatMessageDto.builder()
                .messageId("CMSG-" + UUID.randomUUID())
                .sessionId(sessionId)
                .senderUserId(0L)
                .senderEmail("system@hyrrapp.com")
                .senderName("System")
                .senderRole("ROLE_SYSTEM")
                .senderType("SYSTEM")
                .content(transferNotice)
                .deliveryStatus("DELIVERED")
                .sentAt(Instant.now())
                .build();

        messagesBySessionId.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>()).add(transferMsg);
        persistMessage(transferMsg);
        session.setMessageCount(session.getMessageCount() + 1);
        persistSession(session);
        publishAfterCommit("/topic/chat." + sessionId, transferMsg);

        return session;
    }

    @Override
    @Transactional
    public ChatSessionDto endSession(String sessionId, String reason, Long callerUserId, String callerRole, boolean isStaff) {
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot end chat sessions");
        }

        ChatSessionDto session = lockSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }

        // Authorization check
        requireParticipant(session, callerUserId, isStaff);
        if (isStaff != isSupportRole(callerRole)
                || isStaff != Objects.equals(session.getAssignedAgentId(), callerUserId)) {
            throw new AccessDeniedException("Access denied: caller role does not match chat session participant");
        }

        if (session.getStatus().isTerminal()) {
            return session; // idempotent
        }

        session.setStatus(ChatSessionStatus.ENDED);
        session.setEndedAt(Instant.now());
        session.setEndReason(reason != null && !reason.isBlank() ? reason : (isStaff ? "AGENT_ENDED" : "CUSTOMER_ENDED"));
        session.setUpdatedAt(Instant.now());

        String endNotice = "Chat session has ended (" + session.getEndReason() + ").";
        ChatMessageDto endMsg = ChatMessageDto.builder()
                .messageId("CMSG-" + UUID.randomUUID())
                .sessionId(sessionId)
                .senderUserId(0L)
                .senderEmail("system@hyrrapp.com")
                .senderName("System")
                .senderRole("ROLE_SYSTEM")
                .senderType("SYSTEM")
                .content(endNotice)
                .deliveryStatus("DELIVERED")
                .sentAt(Instant.now())
                .build();

        messagesBySessionId.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>()).add(endMsg);
        persistMessage(endMsg);
        session.setMessageCount(session.getMessageCount() + 1);
        persistSession(session);
        publishAfterCommit("/topic/chat." + sessionId, endMsg);

        log.info("Ended chat session {} with reason: {}", sessionId, session.getEndReason());
        return session;
    }

    @Override
    @Transactional
    public ChatToTicketResultDto convertChatToTicket(String sessionId, ConvertChatToTicketRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, boolean isStaff) {
        // Zero-mutation auditor guard
        if (callerRole != null && (callerRole.contains("AUDITOR") || callerRole.contains("QUALITY_AUDITOR"))) {
            throw new AccessDeniedException("Auditor zero-mutation guard: Quality auditors cannot convert chat sessions into tickets");
        }

        ChatSessionDto session = lockSession(sessionId);
        if (session == null) {
            throw new ResourceNotFoundException("Chat session not found: " + sessionId);
        }

        // Authorization check: customer or support staff
        requireParticipant(session, callerUserId, isStaff);
        if (isStaff != isSupportRole(callerRole)
                || isStaff != Objects.equals(session.getAssignedAgentId(), callerUserId)) {
            throw new AccessDeniedException("Access denied: caller role does not match chat session participant");
        }

        // 1. Idempotency Check (Existing Conversion)
        if (session.getConvertedTicketReference() != null) {
            log.info("Chat session {} was already converted to ticket {}", sessionId, session.getConvertedTicketReference());
            TicketDto existingTicket = supportTicketService.findTicketByReference(session.getConvertedTicketReference()).orElse(null);
            int importedMessages = 0;
            if (supportConversationService != null) {
                try {
                    var transcript = supportConversationService.getConversationMessages(session.getConvertedTicketReference(), 0, 1,
                            callerUserId, callerEmail, isStaff, session.getCompanyId());
                    if (transcript != null) importedMessages = (int) Math.min(Integer.MAX_VALUE, transcript.getTotalElements());
                } catch (RuntimeException e) {
                    log.warn("Could not reload imported transcript count for converted chat {}", sessionId, e);
                }
            }
            return ChatToTicketResultDto.builder()
                    .sessionId(sessionId)
                    .ticketReference(session.getConvertedTicketReference())
                    .ticketId(existingTicket != null ? existingTicket.getId() : null)
                    .subject(existingTicket != null ? existingTicket.getSubject() : session.getSubject())
                    .status("CONVERTED_TO_TICKET")
                    .conversationMessagesImported(importedMessages)
                    .isAlreadyConverted(true)
                    .convertedAt(session.getConvertedAt())
                    .message("Chat session was previously converted to ticket " + session.getConvertedTicketReference())
                    .build();
        }

        // 2. Create the ticket inside this transaction. All ticket/conversation/chat writes share the core DB.
        String description = "Transferred from Live Chat Session " + sessionId + ":\n" + session.getInitialMessage();
        if (request != null && request.getAdditionalNotes() != null && !request.getAdditionalNotes().isBlank()) {
            description += "\n\nAdditional Notes:\n" + request.getAdditionalNotes().trim();
        }

        CreateTicketRequest createReq = CreateTicketRequest.builder()
                .subject("[Live Chat] " + session.getSubject())
                .description(description)
                .channel("LIVE_CHAT")
                .priority(request != null && request.getPriority() != null ? request.getPriority() : "NORMAL")
                .categoryId(request != null ? request.getCategoryId() : null)
                .subcategoryId(request != null ? request.getSubcategoryId() : null)
                .companyId("GLOBAL".equalsIgnoreCase(session.getCompanyId()) ? null : session.getCompanyId())
                .build();

        TicketDto createdTicket = supportTicketService.createTicket(
                createReq,
                session.getCustomerId(),
                session.getCustomerEmail(),
                session.getCustomerName(),
                "live-chat-service"
        );

        if (createdTicket == null || createdTicket.getPublicReference() == null || createdTicket.getPublicReference().isBlank()) {
            throw new IllegalStateException("Ticket creation returned no persisted ticket reference");
        }

        String newTicketRef = createdTicket.getPublicReference();

        // 3. Import every customer-visible chat message. Any failure aborts the whole conversion.
        List<ChatMessageDto> chatMessages = messageRepository != null
                ? messageRepository.findBySession_SessionIdOrderBySentAtAscIdAsc(sessionId).stream().map(this::toDto).toList()
                : messagesBySessionId.getOrDefault(sessionId, Collections.emptyList());
        if (chatMessages.isEmpty()) {
            throw new IllegalStateException("Chat transcript is empty; refusing to convert without the customer conversation");
        }
        int importedCount = 0;

        for (ChatMessageDto msg : chatMessages) {
            if ("SYSTEM".equalsIgnoreCase(msg.getSenderType())) {
                continue; // Skip join/leave system banners from ticket history
            }

            CreateSupportMessageRequest msgReq = new CreateSupportMessageRequest(
                    "[" + msg.getSenderType() + " via Live Chat]: " + msg.getContent(),
                    "chat_" + msg.getMessageId()
            );

            boolean isAgentMsg = "AGENT".equalsIgnoreCase(msg.getSenderType());
            supportConversationService.postMessage(
                    newTicketRef,
                    msgReq,
                    msg.getSenderUserId(),
                    msg.getSenderEmail(),
                    msg.getSenderName(),
                    isAgentMsg ? "ROLE_SUPPORT_AGENT" : "ROLE_USER",
                    isAgentMsg,
                    session.getCompanyId()
            );
            importedCount++;
        }

        if (importedCount == 0) {
            throw new IllegalStateException("No customer-visible chat messages were imported; refusing partial conversion");
        }

        // 4. Mark the session converted only after ticket and transcript persistence have succeeded.
        session.setStatus(ChatSessionStatus.CONVERTED_TO_TICKET);
        session.setConvertedTicketReference(newTicketRef);
        session.setConvertedAt(Instant.now());
        session.setEndedAt(Instant.now());
        session.setEndReason("CONVERTED_TO_TICKET");
        session.setUpdatedAt(Instant.now());
        persistSession(session);

        // 5. Record conversion in the ticket timeline.
        if (ticketHistoryService != null) {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .publicReference(newTicketRef)
                    .activityType("CHAT_CONVERTED_TO_TICKET")
                    .summary("Support ticket created from live chat session " + sessionId)
                    .description("Imported " + importedCount + " messages from live chat session " + sessionId)
                    .visibility("CUSTOMER_VISIBLE")
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .actorDisplayName(callerName)
                    .actorType(isStaff ? "AGENT" : "CUSTOMER")
                    .build());
        }

        // 7. Broadcast completion to WebSocket session
        publishAfterCommit("/topic/chat." + sessionId, Map.of(
                "eventType", "CONVERTED_TO_TICKET",
                "sessionId", sessionId,
                "ticketReference", newTicketRef
        ));

        log.info("Successfully converted chat session {} into ticket {}", sessionId, newTicketRef);

        return ChatToTicketResultDto.builder()
                .sessionId(sessionId)
                .ticketReference(newTicketRef)
                .ticketId(createdTicket.getId())
                .subject(createdTicket.getSubject())
                .status("CONVERTED_TO_TICKET")
                .conversationMessagesImported(importedCount)
                .isAlreadyConverted(false)
                .convertedAt(session.getConvertedAt())
                .message("Chat session converted successfully to ticket " + newTicketRef)
                .build();
    }

    @Override
    public List<ChatSessionDto> getQueuedSessions(String queueId, Long agentUserId, String agentScope) {
        if (sessionRepository != null) {
            List<ChatSessionStatus> statuses = List.of(ChatSessionStatus.QUEUED, ChatSessionStatus.WAITING);
            var rows = queueId == null || queueId.isBlank()
                    ? sessionRepository.findByStatusInOrderByCreatedAtAscIdAsc(statuses, PageRequest.of(0, 100))
                    : sessionRepository.findByQueueIdIgnoreCaseAndStatusInOrderByCreatedAtAscIdAsc(queueId, statuses, PageRequest.of(0, 100));
            return rows.stream().map(this::toDto).toList();
        }
        return sessionsById.values().stream()
                .filter(s -> s.getStatus() == ChatSessionStatus.QUEUED || s.getStatus() == ChatSessionStatus.WAITING)
                .filter(s -> queueId == null || queueId.isBlank() || queueId.equalsIgnoreCase(s.getQueueId()))
                .sorted(Comparator.comparing(ChatSessionDto::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public List<ChatSessionDto> getAgentActiveSessions(Long agentUserId) {
        if (agentUserId == null) return Collections.emptyList();
        if (sessionRepository != null) return sessionRepository.findByAssignedAgentIdAndStatusInOrderByLastActivityAtDesc(agentUserId,
                List.of(ChatSessionStatus.ASSIGNED, ChatSessionStatus.ACTIVE, ChatSessionStatus.WAITING_FOR_CUSTOMER, ChatSessionStatus.WAITING_FOR_AGENT), PageRequest.of(0, 100)).stream().map(this::toDto).toList();
        return sessionsById.values().stream()
                .filter(s -> Objects.equals(s.getAssignedAgentId(), agentUserId))
                .filter(s -> !s.getStatus().isTerminal())
                .sorted(Comparator.comparing(ChatSessionDto::getLastActivityAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public List<ChatSessionDto> getCustomerSessions(Long customerId) {
        if (customerId == null) return Collections.emptyList();
        if (sessionRepository != null) return sessionRepository.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId, PageRequest.of(0, 100)).stream().map(this::toDto).toList();
        return sessionsById.values().stream()
                .filter(s -> Objects.equals(s.getCustomerId(), customerId))
                .sorted(Comparator.comparing(ChatSessionDto::getCreatedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public ChatAvailabilityDto getAvailability(String queueId) {
        String effectiveQueueId = queueId == null || queueId.isBlank() ? "QUEUE-GENERAL-SUPPORT" : queueId.trim();
        List<ChatSessionStatus> waitingStatuses = List.of(ChatSessionStatus.QUEUED, ChatSessionStatus.WAITING);
        long queued = sessionRepository != null
                ? sessionRepository.countByQueueIdIgnoreCaseAndStatusIn(effectiveQueueId, waitingStatuses)
                : sessionsById.values().stream()
                    .filter(s -> effectiveQueueId.equalsIgnoreCase(s.getQueueId()))
                    .filter(s -> waitingStatuses.contains(s.getStatus())).count();
        int queuedCount = (int) Math.min(Integer.MAX_VALUE, queued);

        int onlineCount = 0;
        try {
            if (agentAvailabilityService != null) {
                List<AgentAvailabilityDto> agents = agentAvailabilityService.getAllAgentAvailabilities(null);
                if (agents != null) {
                    onlineCount = (int) agents.stream()
                            .filter(Objects::nonNull)
                            .filter(agent -> "AVAILABLE".equalsIgnoreCase(agent.getStatus()))
                            .filter(agent -> agent.getRemainingCapacity() > 0)
                            .count();
                }
            }
        } catch (Exception e) {
            log.warn("Could not determine live support agent availability", e);
        }

        int waitTime = 0;
        if (queuedCount > 0 && onlineCount > 0) {
            long waves = ((long) queuedCount + onlineCount - 1L) / onlineCount;
            long estimate = waves * Math.max(1, averageSecondsPerSession);
            waitTime = (int) Math.min(Integer.MAX_VALUE, estimate);
        }

        return ChatAvailabilityDto.builder()
                .available(onlineCount > 0)
                .onlineAgentsCount(onlineCount)
                .queuedSessionsCount(queuedCount)
                .estimatedWaitTimeSeconds(waitTime)
                .availableQueues(List.of("QUEUE-GENERAL-SUPPORT", "QUEUE-TECHNICAL-SUPPORT", "QUEUE-BILLING-SUPPORT"))
                .operatingHoursNotice("Live Chat is available 24/7 for Enterprise Support.")
                .build();
    }

    private void broadcastWebSocketMessage(String destination, Object payload) {
        if (messagingTemplate != null) {
            try {
                messagingTemplate.convertAndSend(destination, payload);
            } catch (Exception e) {
                log.debug("WebSocket broadcast skipped or failed to {}: {}", destination, e.getMessage());
            }
        }
    }

    private boolean isSupportRole(String role) {
        return role != null && (role.startsWith("ROLE_SUPPORT_")
                || "ROLE_ADMIN".equals(role) || "ROLE_SUPER_ADMIN".equals(role));
    }
}
