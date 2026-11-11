package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssociateJobToCampaignRequest {

    @NotNull(message = "Job ID is required")
    private Long jobId;

    @Builder.Default
    private Integer displayPriority = 0;

    private String customNotes;
}

