package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateInvestigationNoteRequest {

    private String noteType;

    @NotBlank(message = "content is required")
    private String content;
}

