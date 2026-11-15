package com.hyrrapp.modules.support.security.operations.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddIncidentNoteRequest {

    @NotBlank(message = "Note content cannot be blank")
    private String content;

    @Builder.Default
    private String noteCategory = "INVESTIGATION";

    @Builder.Default
    private Boolean isRestricted = false;
}

