package com.hyrrapp.modules.support.ticket.history.dto;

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
public class CreateResolutionRecordRequest {
    @NotBlank(message = "resolutionSummary is required")
    @Size(min = 10, max = 4000, message = "resolutionSummary must be between 10 and 4000 characters")
    private String resolutionSummary;

    private String resolutionCategory;
    private String resolutionMethod;
    private String supportingEvidenceUrl;
}

