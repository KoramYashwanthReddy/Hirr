package com.hyrrapp.modules.support.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateChatSessionRequest {

    @NotBlank(message = "Subject is required")
    @Size(min = 3, max = 255, message = "Subject must be between 3 and 255 characters")
    private String subject;

    @NotBlank(message = "Initial message is required")
    @Size(min = 2, max = 2000, message = "Initial message must be between 2 and 2000 characters")
    private String initialMessage;

    private String queueId;
    private String companyId;
    private String clientIdempotencyKey;
}

