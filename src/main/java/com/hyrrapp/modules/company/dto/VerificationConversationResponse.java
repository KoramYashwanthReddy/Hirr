package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationConversationResponse {

    private Long id;
    private Long caseId;
    private String caseNumber;
    private Long companyId;
    private String companyName;
    private VerificationStageType stageType;
    private String stageDisplayName;
    private Long correctionRequestId;
    private String correctionCategory;
    private Long supportTicketId;
    private String supportTicketNumber;
    private String topic;
    private String status; // ACTIVE, RESOLVED, ARCHIVED
    private String createdByName;
    private String assignedReviewerName; // Masked as "Hirr Compliance Team" for company users
    private String lastMessagePreview;
    private String lastMessageSenderRole;
    private LocalDateTime lastMessageAt;
    private Long unreadCount;
    private Boolean hasUnread;
    private Boolean requiresResponse;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
