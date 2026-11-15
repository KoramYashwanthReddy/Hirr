package com.hyrrapp.modules.support.automation.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewRuleRequest {

    @NotBlank(message = "Decision is required (APPROVED or REJECTED)")
    private String decision; // APPROVED, REJECTED

    private String comments;
}

