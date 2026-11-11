package com.hyrrapp.modules.referral.dto;

import com.hyrrapp.modules.referral.model.ShareInteractionOutcome;
import com.hyrrapp.modules.referral.model.SharingChannel;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordShareInteractionRequest {

    @NotNull(message = "Sharing channel is required")
    private SharingChannel channel;

    @NotNull(message = "Interaction outcome is required")
    private ShareInteractionOutcome outcome;

    @Size(max = 128, message = "Idempotency key cannot exceed 128 characters")
    private String idempotencyKey;

    private LocalDateTime clientTimestamp;

    private Map<String, Object> metadata;
}

