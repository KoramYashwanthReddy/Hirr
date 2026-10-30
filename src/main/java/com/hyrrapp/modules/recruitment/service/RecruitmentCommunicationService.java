package com.hyrrapp.modules.recruitment.service;

import com.hyrrapp.modules.recruitment.dto.*;
import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;

import java.util.List;

public interface RecruitmentCommunicationService {

    RecruitmentCommunicationDto sendCommunication(Long companyId, SendRecruitmentCommunicationRequest request, String username);

    List<RecruitmentCommunicationDto> getApplicationCommunications(Long companyId, Long applicationId, String username);

    List<RecruitmentCommunicationDto> getCandidateCommunications(Long companyId, Long candidateId, String username);

    RecruitmentCommunicationDto getCommunicationById(Long companyId, Long communicationId, String username);

    RecruitmentCommunicationDto resendCommunication(Long companyId, Long communicationId, String username);

    List<RecruitmentCommunicationDeliveryAttemptDto> getDeliveryAttempts(Long companyId, Long communicationId, String username);

    List<RecruitmentCommunicationDto> getCandidateCommunications(String candidateEmail);

    RecruitmentCommunicationDto markAsRead(Long communicationId, String candidateEmail);

    RecruitmentCommunicationDto replyToCommunication(Long communicationId, CandidateReplyRequest request, String candidateEmail);

    void handleInterviewEvent(Long interviewId, CommunicationCategory category, String notes);

    void handleApplicationStatusEvent(Long applicationId, String fromStatus, String toStatus, String notes);
}

