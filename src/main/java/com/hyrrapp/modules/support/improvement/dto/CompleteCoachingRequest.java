package com.hyrrapp.modules.support.improvement.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteCoachingRequest {

    private String privateNotes;

    @NotBlank(message = "agentVisibleNotes is required")
    private String agentVisibleNotes;

    private String agreedActions;

    private LocalDate followUpDate;

    @NotBlank(message = "outcomeSummary is required")
    private String outcomeSummary;
}

