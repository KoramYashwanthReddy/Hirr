package com.hyrrapp.modules.billing.dto.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CohortMatrixDto {
    private String cohortType;

    @Builder.Default
    private List<String> intervals = new ArrayList<>();

    @Builder.Default
    private List<CohortRetentionRowDto> rows = new ArrayList<>();

    @Builder.Default
    private List<Double> averageRetentionByMonth = new ArrayList<>();
}
