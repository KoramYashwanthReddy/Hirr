package com.hyrrapp.modules.referral.outbox.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReplayOutboxEventResponse {
    private String eventId;
    private boolean replayed;
    private String status;
    private String message;
}

