package com.hyrrapp.modules.support.ticket.lifecycle.mutation.dto;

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
public class TicketFollowUpRequest {
    @NotBlank(message = "Follow-up message is required")
    @Size(min = 5, max = 2000, message = "Follow-up message must be between 5 and 2000 characters")
    private String message;

    private String idempotencyKey;
}

