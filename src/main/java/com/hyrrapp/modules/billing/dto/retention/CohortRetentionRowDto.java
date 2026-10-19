package com.hyrrapp.modules.billing.dto.retention;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CohortRetentionRowDto {
    private String cohortMonth;
    private String cohortType;
    private long originalCohortSize;
    private BigDecimal startingMrr;

    @Builder.Default
    private List<Long> retainedCounts = new ArrayList<>();

    @Builder.Default
    private List<Double> retentionPercentages = new ArrayList<>();

    @Builder.Default
    private List<BigDecimal> retainedMrrList = new ArrayList<>();
}
