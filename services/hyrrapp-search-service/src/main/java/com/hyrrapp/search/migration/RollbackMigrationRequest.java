package com.hyrrapp.search.migration;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackMigrationRequest {

    @NotBlank(message = "Migration ID is required")
    private String migrationId;

    @NotBlank(message = "Rollback reason is required")
    private String reason;
}

