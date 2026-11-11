package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.MigrationExecutionMode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteCreditMigrationRequest {

    private Long companyId;

    @NotNull(message = "Execution mode is required")
    @Builder.Default
    private MigrationExecutionMode executionMode = MigrationExecutionMode.DRY_RUN;

    @Builder.Default
    private String migrationVersion = "V217_1";

    @Min(value = 1, message = "Batch size must be at least 1")
    @Max(value = 500, message = "Batch size cannot exceed 500")
    @Builder.Default
    private Integer batchSize = 100;

    @NotBlank(message = "Idempotency key is required")
    private String idempotencyKey;
}

