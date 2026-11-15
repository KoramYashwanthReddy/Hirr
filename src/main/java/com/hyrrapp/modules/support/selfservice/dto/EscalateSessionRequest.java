package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EscalateSessionRequest {

    @Size(max = 255, message = "Subject must not exceed 255 characters")
    private String subject;

    @Size(max = 2000, message = "Custom notes must not exceed 2000 characters")
    private String customNotes;

    @Size(max = 32, message = "Urgency must not exceed 32 characters")
    private String urgency;
}

