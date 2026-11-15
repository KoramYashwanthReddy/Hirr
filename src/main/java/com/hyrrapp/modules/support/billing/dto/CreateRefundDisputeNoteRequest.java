package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateRefundDisputeNoteRequest {
    @Builder.Default
    private String noteType = "INVESTIGATION";

    @NotBlank(message = "Note content is required")
    private String content;

    @Builder.Default
    private Boolean customerVisible = false;
}
