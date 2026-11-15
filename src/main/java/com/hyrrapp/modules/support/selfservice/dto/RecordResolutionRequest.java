package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordResolutionRequest {

    @NotNull(message = "Resolved flag is required")
    private Boolean resolved;

    @Size(max = 1000, message = "Feedback notes must not exceed 1000 characters")
    private String feedbackNotes;
}

