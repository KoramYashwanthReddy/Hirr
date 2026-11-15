package com.hyrrapp.modules.support.copilot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDraftRequest {
    @NotBlank(message = "Action is required (SAVE_EDIT, APPROVE_FOR_COMPOSER, APPROVE_AND_SEND, DISCARD)")
    private String action;

    @Size(max = 8000, message = "Draft content cannot exceed 8000 characters")
    private String editedContent;

    private boolean humanReviewedConfirmed;
}

