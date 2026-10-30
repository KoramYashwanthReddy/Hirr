package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.CompensationSourceType;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComparisonItemReference {

    @NotNull(message = "Source type is mandatory (JOB_ADVERTISEMENT or PERSONAL_OFFER)")
    private CompensationSourceType sourceType;

    @NotNull(message = "Source ID is mandatory")
    private Long sourceId;
}

