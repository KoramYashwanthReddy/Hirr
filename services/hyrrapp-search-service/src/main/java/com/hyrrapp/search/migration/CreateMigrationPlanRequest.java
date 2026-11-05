package com.hyrrapp.search.migration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMigrationPlanRequest {

    /**
     * Index family code or name (e.g. "JOB", "CANDIDATE", "COMPANY", "DOCUMENT").
     */
    @NotBlank(message = "Index family is required")
    private String family;

    /**
     * Target schema version (defaults to current + 1 if null).
     */
    private Integer targetSchemaVersion;

    /**
     * Optional custom mapping JSON override if schema is evolving.
     */
    private String customMappingJson;
}

