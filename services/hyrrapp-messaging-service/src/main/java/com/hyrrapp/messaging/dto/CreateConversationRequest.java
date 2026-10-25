package com.hyrrapp.messaging.dto;

import com.hyrrapp.messaging.domain.ConversationType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateConversationRequest {

    @NotNull(message = "Conversation type is required")
    private ConversationType type;

    private String title;

    private Long recipientId;

    private List<Long> participantIds;

    private String initialMessage;
}
