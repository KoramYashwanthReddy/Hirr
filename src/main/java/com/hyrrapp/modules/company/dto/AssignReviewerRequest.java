package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignReviewerRequest {

    @NotNull(message = "Reviewer user ID is required")
    private Long reviewerUserId;

    private String notes;
}
