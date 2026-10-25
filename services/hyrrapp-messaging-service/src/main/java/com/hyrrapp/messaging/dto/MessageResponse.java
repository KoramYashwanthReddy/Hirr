package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.MessageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MessageResponse {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String senderType;
    private String senderName;
    private MessageType type;
    private String content;
    private boolean isEdited;
    private boolean isDeleted;
    private Long replyToMessageId;
    private List<Long> readBy;
    private List<MessageAttachmentDto> attachments;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
