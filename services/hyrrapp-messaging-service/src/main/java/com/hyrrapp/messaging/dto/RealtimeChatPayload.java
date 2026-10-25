package com.hyrrapp.messaging.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RealtimeChatPayload {

    private String eventType; // MESSAGE_CREATED, MESSAGE_EDITED, MESSAGE_DELETED, READ_RECEIPT, TYPING_INDICATOR

    private Long conversationId;

    private Long senderId;

    private Long recipientId;

    private MessageResponse message;

    private String note;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    @Builder.Default
    private LocalDateTime timestamp = LocalDateTime.now();
}
