package com.hyrrapp.modules.billing.dto.publishing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanValidationResultDto {
    private Long versionId;
    private String planCode;
    private Integer versionNumber;
    private boolean valid;

    @Builder.Default
    private List<ValidationIssueDto> issues = new ArrayList<>();

    private Instant validatedAt;
}
