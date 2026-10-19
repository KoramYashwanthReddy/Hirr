package com.hyrrapp.modules.billing.dto.analytics;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueSnapshotGenerateRequest {
    @NotNull(message = "snapshotDate is required")
    private LocalDate snapshotDate;

    @Builder.Default
    private String periodType = "DAILY";

    @Builder.Default
    private String currency = "INR";
}
