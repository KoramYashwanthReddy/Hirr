package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCorrectiveActionRequest {

    @Size(max = 32, message = "Status must not exceed 32 characters")
    private String status; // OPEN, IN_PROGRESS, BLOCKED, COMPLETED, CANCELLED

    @Size(max = 2000, message = "Resolution notes must not exceed 2000 characters")
    private String resolutionNotes;

    private Boolean verified;
}

