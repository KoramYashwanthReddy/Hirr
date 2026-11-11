package com.hyrrapp.modules.referral.dispute.dto;

import com.hyrrapp.modules.referral.dispute.enums.DisputeMessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisputeMessageDto {

    private Long id;
    private Long disputeId;
    private Long senderUserId;
    private String senderEmail;
    private String senderRole;
    private DisputeMessageType messageType;
    private String messageText;
    private LocalDateTime createdAt;
}

