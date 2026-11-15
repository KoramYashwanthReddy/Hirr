package com.hyrrapp.modules.jobs.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Module 46: Execution result from safe, non-destructive expand-and-contract backfill.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustedJobSearchBackfillResultDto {

    private LocalDateTime executedAt;
    private String executedBy;
    private String status;

    private long jobsSalaryDisclosedBackfilled;
    private long jobsWorkModeBackfilled;
    private long rowsDeleted; // Must strictly be 0

    private String message;
}

