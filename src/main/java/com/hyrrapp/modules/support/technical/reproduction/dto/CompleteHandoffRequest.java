package com.hyrrapp.modules.support.technical.reproduction.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteHandoffRequest {

    @NotBlank(message = "resolutionReference is required")
    private String resolutionReference;

    private String engineeringResponseNotes;
}

