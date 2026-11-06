package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DuplicateReviewActionRequest {

    @NotNull(message = "Review action is required")
    private DuplicateReviewStatus action;

    private String notes;

    /**
     * Optional target root document ID when action is LINK_RESUME_VERSION.
     */
    private Long targetRootDocumentId;
}

