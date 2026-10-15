package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CommunicationOverviewResponse {

    private long totalConversations;
    private long unreadConversations;
    private long unreadMessages;
    private long requiresResponseCount;
    private long openSupportTicketsCount;
    private String activeCaseNumber;
    private String caseStatus;
    private String currentStage;
    private List<VerificationMessageResponse> recentMessages;
    private List<VerificationConversationResponse> recentConversations;
}
