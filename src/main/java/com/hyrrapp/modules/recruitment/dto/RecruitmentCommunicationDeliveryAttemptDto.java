package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import com.hyrrapp.modules.recruitment.enums.CommunicationDeliveryStatus;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunicationDeliveryAttemptDto {

    private Long id;
    private Long communicationId;
    private Long companyId;
    private Integer attemptNumber;
    private CommunicationChannel channel;
    private LocalDateTime attemptedAt;
    private CommunicationDeliveryStatus deliveryStatus;
    private String providerMessageId;
    private String providerResponse;
    private String errorMessage;
    private Boolean isResend;
    private Long actorUserId;
    private LocalDateTime createdAt;
}

