package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationBulkActionType;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkActionRequest {

    @NotNull(message = "Bulk action type is required")
    private VerificationBulkActionType action;

    @NotEmpty(message = "At least one verification case must be selected")
    @Size(max = 100, message = "Maximum 100 verification cases allowed per bulk operation")
    private List<Long> caseIds;

    private Long targetReviewerUserId;

    private String reason;

    private String notes;

    private String category;

    private List<String> requestedFields;

    private VerificationStageType stageType;

    private String idempotencyKey;

    @Builder.Default
    private boolean allOrNothing = false;
}
