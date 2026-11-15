package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.FeedbackResponseDto;
import com.hyrrapp.modules.support.experience.dto.SubmitFeedbackResponseRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;

public interface FeedbackCollectionService {
    FeedbackResponseDto submitFeedback(String ticketReference, SubmitFeedbackResponseRequest request, UserPrincipal principal);
    FeedbackResponseDto getResponseByTicket(String ticketReference, UserPrincipal principal);
    FeedbackResponseDto getResponse(String responseId, UserPrincipal principal);
    Page<FeedbackResponseDto> searchResponses(String companyId, String surveyId, String sentiment, LocalDateTime start, LocalDateTime end, boolean includeComments, Pageable pageable);
}

