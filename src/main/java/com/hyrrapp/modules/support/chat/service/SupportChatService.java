package com.hyrrapp.modules.support.chat.service;

import com.hyrrapp.modules.support.chat.dto.*;

import java.util.List;

public interface SupportChatService {

    ChatSessionDto createSession(CreateChatSessionRequest request, Long customerId, String customerEmail, String customerName);

    ChatSessionDto getSession(String sessionId, Long callerUserId, boolean isStaff);

    void requireSessionParticipant(String sessionId, Long callerUserId, boolean isSupportStaff);

    List<ChatMessageDto> getSessionMessages(String sessionId, int page, int size, Long callerUserId, boolean isStaff);

    ChatMessageDto postMessage(String sessionId, SendChatMessageRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, String senderType);

    ChatSessionDto acceptSession(String sessionId, Long agentUserId, String agentEmail, String agentName, String agentRole);

    ChatSessionDto transferSession(String sessionId, TransferChatSessionRequest request, Long callerUserId, String callerRole);

    ChatSessionDto endSession(String sessionId, String reason, Long callerUserId, String callerRole, boolean isStaff);

    ChatToTicketResultDto convertChatToTicket(String sessionId, ConvertChatToTicketRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, boolean isStaff);

    List<ChatSessionDto> getQueuedSessions(String queueId, Long agentUserId, String agentScope);

    List<ChatSessionDto> getAgentActiveSessions(Long agentUserId);

    List<ChatSessionDto> getCustomerSessions(Long customerId);

    ChatAvailabilityDto getAvailability(String queueId);
}

