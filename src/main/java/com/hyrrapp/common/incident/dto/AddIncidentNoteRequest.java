package com.hyrrapp.common.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddIncidentNoteRequest {

    @NotBlank(message = "Note content is required")
    private String content;

    @Builder.Default
    private String noteCategory = "OBSERVATION";
}

