package com.hyrrapp.modules.support.chat.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransferChatSessionRequest {

    @NotBlank(message = "Target queueId is required")
    private String targetQueueId;

    private Long targetAgentId;
    private String transferReason;
}

