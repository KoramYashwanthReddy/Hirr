package com.hyrrapp.modules.calendar.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidateUrlRequest {

    @NotBlank(message = "URL to validate is required")
    private String url;

    private String context; // e.g. "MEETING_LINK", "WEBHOOK", "SYNC_ENDPOINT"
}
