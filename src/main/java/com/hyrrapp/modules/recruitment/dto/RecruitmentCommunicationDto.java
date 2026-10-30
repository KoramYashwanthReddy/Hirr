package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.enums.CommunicationDeliveryStatus;
import com.hyrrapp.modules.recruitment.enums.CommunicationSenderType;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunicationDto {

    private Long id;
    private Long companyId;
    private Long applicationId;
    private Long candidateId;
    private Long senderUserId;
    private CommunicationSenderType senderType;
    private String senderName;
    private Long recipientUserId;
    private String recipientEmail;
    private String recipientName;
    private CommunicationChannel channel;
    private CommunicationCategory category;
    private String subject;
    private String content;
    private String templateKey;
    private CommunicationDeliveryStatus deliveryStatus;
    private Long relatedInterviewId;
    private Long relatedOfferId;
    private Long relatedPreHireCaseId;
    private Boolean isCandidateFacing;
    private Boolean isConfidential;
    private LocalDateTime readAt;
    private String failureReason;
    private Integer retryCount;
    private Integer maxRetries;
    private LocalDateTime nextRetryAt;
    private String idempotencyKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<RecruitmentCommunicationDeliveryAttemptDto> deliveryAttempts;
}

