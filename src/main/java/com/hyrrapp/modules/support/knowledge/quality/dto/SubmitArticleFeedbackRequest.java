package com.hyrrapp.modules.support.knowledge.quality.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitArticleFeedbackRequest {

    @NotNull(message = "Helpfulness flag is required")
    private Boolean helpful;

    @NotBlank(message = "Feedback category is required")
    @Size(max = 64, message = "Category must not exceed 64 characters")
    private String category;

    @Size(max = 2000, message = "Comment must not exceed 2000 characters")
    private String comment;
}

