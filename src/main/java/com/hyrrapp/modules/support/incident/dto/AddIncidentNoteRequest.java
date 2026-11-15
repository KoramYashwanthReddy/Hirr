package com.hyrrapp.modules.support.incident.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddIncidentNoteRequest {

    @Builder.Default
    private String noteCategory = "OPERATIONAL_UPDATE";

    @NotBlank(message = "Note content cannot be empty")
    private String content;
}

