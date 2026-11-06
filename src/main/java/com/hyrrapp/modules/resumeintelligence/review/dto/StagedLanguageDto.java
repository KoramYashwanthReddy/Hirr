package com.hyrrapp.modules.resumeintelligence.review.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StagedLanguageDto {
    private Long id;

    @Size(max = 100, message = "Language name cannot exceed 100 characters")
    private String language;

    @Size(max = 50, message = "Proficiency cannot exceed 50 characters")
    private String proficiency;
}

