package com.hyrrapp.modules.support.experience.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.CreateInvitationRequest;
import com.hyrrapp.modules.support.experience.dto.FeedbackInvitationDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface FeedbackInvitationService {
    FeedbackInvitationDto createInvitation(CreateInvitationRequest request, UserPrincipal principal);
    FeedbackInvitationDto getInvitation(String invitationId);
    FeedbackInvitationDto getInvitationByReference(String reference);
    Page<FeedbackInvitationDto> searchInvitations(String status, String companyId, Long customerId, Pageable pageable);
    FeedbackInvitationDto cancelInvitation(String invitationId, String reason, UserPrincipal principal);
    FeedbackInvitationDto processResolutionEvent(String ticketReference);
}

