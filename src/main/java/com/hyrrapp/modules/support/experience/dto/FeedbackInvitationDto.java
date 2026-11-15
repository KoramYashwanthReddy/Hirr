package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedbackInvitationDto {
    private String invitationId;
    private String invitationReference;
    private String ticketReference;
    private Long ticketId;
    private Long customerId;
    private String customerEmail;
    private String customerName;
    private String companyId;
    private String companyName;
    private String surveyId;
    private Integer surveyVersion;
    private String channel;
    private String status;
    private String failureReason;
    private LocalDateTime sentAt;
    private LocalDateTime openedAt;
    private LocalDateTime respondedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

