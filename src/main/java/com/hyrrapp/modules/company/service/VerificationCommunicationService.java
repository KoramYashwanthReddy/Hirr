package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import org.springframework.data.domain.Pageable;

public interface VerificationCommunicationService {

    CommunicationOverviewResponse getCommunicationOverview(Long companyId, String userEmail);

    PageResponse<VerificationConversationResponse> getConversations(
            Long companyId,
            String status,
            VerificationStageType stageType,
            String search,
            String userEmail,
            Pageable pageable
    );

    VerificationConversationResponse getConversation(Long companyId, Long conversationId, String userEmail);

    VerificationConversationResponse createConversation(
            Long companyId,
            CreateConversationRequest request,
            String userEmail
    );

    PageResponse<VerificationMessageResponse> getConversationMessages(
            Long companyId,
            Long conversationId,
            String userEmail,
            Pageable pageable
    );

    VerificationMessageResponse sendMessage(
            Long companyId,
            Long conversationId,
            SendVerificationMessageRequest request,
            String userEmail
    );

    void markConversationAsRead(Long companyId, Long conversationId, String userEmail);

    long getUnreadMessageCount(Long companyId, String userEmail);

    java.util.List<ConversationParticipantResponse> getConversationParticipants(
            Long companyId,
            Long conversationId,
            String userEmail
    );

    void deleteMessage(
            Long companyId,
            Long conversationId,
            Long messageId,
            String userEmail
    );
}
