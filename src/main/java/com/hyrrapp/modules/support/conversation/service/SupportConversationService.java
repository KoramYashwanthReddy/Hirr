package com.hyrrapp.modules.support.conversation.service;

import com.hyrrapp.modules.support.conversation.dto.CreateSupportMessageRequest;
import com.hyrrapp.modules.support.conversation.dto.SupportConversationDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;

public interface SupportConversationService {

    SupportConversationDto getOrCreateConversationForTicket(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope);

    SupportConversationDto getConversationByReference(String ticketReference, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope);

    SupportMessagePageResponse getConversationMessages(String ticketReference, int page, int size, Long callerUserId, String callerEmail, boolean isSupportStaff, String companyScope);

    SupportMessageDto postMessage(String ticketReference, CreateSupportMessageRequest request, Long callerUserId, String callerEmail, String callerName, String callerRole, boolean isSupportStaff, String companyScope);

    SupportMessageDto editMessage(String ticketReference, String messageId, String newContent, Long callerUserId, boolean isSupportStaff);
}

