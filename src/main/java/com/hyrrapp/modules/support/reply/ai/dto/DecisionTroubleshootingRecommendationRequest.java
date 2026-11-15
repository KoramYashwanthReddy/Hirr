package com.hyrrapp.modules.support.reply.ai.dto;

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
public class DecisionTroubleshootingRecommendationRequest {

    @NotBlank(message = "Decision is required")
    private String decision; // ACCEPTED, REJECTED, EXECUTED

    @Size(max = 500, message = "Review notes cannot exceed 500 characters")
    private String reviewNotes;
}

