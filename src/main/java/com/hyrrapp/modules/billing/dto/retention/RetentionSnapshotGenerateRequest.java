package com.hyrrapp.modules.billing.dto.retention;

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
public class RetentionSnapshotGenerateRequest {

    @NotNull(message = "Snapshot date is required")
    private LocalDate snapshotDate;

    @Builder.Default
    private String periodType = "MONTHLY";

    @Builder.Default
    private String cohortType = "FIRST_PAID";
}
