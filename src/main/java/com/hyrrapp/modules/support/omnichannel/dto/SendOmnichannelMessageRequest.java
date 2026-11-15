package com.hyrrapp.modules.support.omnichannel.dto;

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
public class SendOmnichannelMessageRequest {

    @NotBlank(message = "Channel ID is required (IN_APP, EMAIL, LIVE_CHAT)")
    private String channelId;

    @NotBlank(message = "Recipient identity is required")
    private String recipientIdentity;

    @NotBlank(message = "Message content is required")
    @Size(min = 1, max = 10000, message = "Message content must be between 1 and 10000 characters")
    private String content;

    @NotBlank(message = "Idempotency key is required to prevent duplicate outbound sends")
    private String idempotencyKey;

    private String visibility; // PUBLIC or INTERNAL (INTERNAL only allowed on IN_APP for support agents)
    private String replyToMessageId;
    private List<OmnichannelAttachmentInputDto> attachments;

    // Optional provider simulation outcome for testing failure/timeout/rate-limit handling
    private String simulatedProviderOutcome; // SENT, DELIVERED, TEMPORARY_PROVIDER_OUTAGE, RATE_LIMIT, INVALID_DESTINATION, PERMANENT_REJECTION, AMBIGUOUS_TIMEOUT
}

