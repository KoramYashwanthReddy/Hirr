package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StageReviewDecisionRequest {
    @NotBlank(message = "Decision is required")
    private String decision; // APPROVE (or COMPLETED), REQUEST_CHANGES (or ACTION_REQUIRED), REJECT

    private String notes;

    private String reason;

    private String category;

    private List<String> requestedFields;
    private Long documentId;
    private String requiredAction;
}
