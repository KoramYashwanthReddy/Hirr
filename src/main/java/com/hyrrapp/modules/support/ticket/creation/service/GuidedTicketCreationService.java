package com.hyrrapp.modules.support.ticket.creation.service;

import com.hyrrapp.modules.support.ticket.classification.dto.CustomFieldDefinitionDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketFormConfigDto;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionRequest;
import com.hyrrapp.modules.support.ticket.creation.dto.GuidedTicketSubmissionResponse;

import java.util.List;

public interface GuidedTicketCreationService {

    GuidedTicketFormConfigDto getGuidedFormConfiguration(Long userId, String email, String displayName, boolean isSupportAgent);

    List<CustomFieldDefinitionDto> getDynamicCustomFields(Long categoryId, Long subcategoryId, boolean isSupportAgent);

    GuidedTicketSubmissionResponse submitGuidedTicket(
            GuidedTicketSubmissionRequest request,
            Long requesterUserId,
            String requesterEmail,
            String requesterName,
            boolean isSupportAgent,
            String clientIp,
            String idempotencyKeyHeader);
}

