package com.hyrrapp.modules.support.conversation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CreateSupportMessageRequest {

    @NotBlank(message = "Message content is required and cannot be blank")
    @Size(min = 1, max = 5000, message = "Message content must be between 1 and 5000 characters")
    private String content;

    private String clientIdempotencyKey;

    public CreateSupportMessageRequest() {}

    public CreateSupportMessageRequest(String content) {
        this.content = content;
    }

    public CreateSupportMessageRequest(String content, String clientIdempotencyKey) {
        this.content = content;
        this.clientIdempotencyKey = clientIdempotencyKey;
    }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public String getClientIdempotencyKey() { return clientIdempotencyKey; }
    public void setClientIdempotencyKey(String clientIdempotencyKey) { this.clientIdempotencyKey = clientIdempotencyKey; }
}

