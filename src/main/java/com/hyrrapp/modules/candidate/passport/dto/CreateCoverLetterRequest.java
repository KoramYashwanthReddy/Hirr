package com.hyrrapp.modules.candidate.passport.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCoverLetterRequest {

    @NotBlank(message = "Cover letter title is required")
    private String title;

    @NotBlank(message = "Cover letter content is required")
    private String content;

    private Boolean isDefault;
}

