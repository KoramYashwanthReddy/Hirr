package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.InMailStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InMailResponse {
    private Long id;
    private Long conversationId;
    private Long messageId;
    private Long senderId;
    private Long recipientId;
    private Long companyId;
    private String subject;
    private String content;
    private InMailStatus status;
    private String responseNote;
    private boolean creditRefunded;
    private LocalDateTime respondedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
