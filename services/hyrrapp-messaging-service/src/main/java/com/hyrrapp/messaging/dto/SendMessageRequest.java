package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.MessageType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {

    @NotBlank(message = "Message content cannot be blank")
    @Size(max = 4000, message = "Message content must not exceed 4000 characters")
    private String content;

    @Builder.Default
    private MessageType type = MessageType.TEXT;

    private Long replyToMessageId;

    private List<MessageAttachmentDto> attachments;
}
