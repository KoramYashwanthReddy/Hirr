package com.hyrrapp.common.integration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BoundaryHealthDto {
    private String boundaryKey;
    private String boundaryName;
    private String status; // HEALTHY, WARNING, FAILED
    private Integer scenariosCount;
    private Integer assertionsPassed;
    private Integer assertionsFailed;
    private OffsetDateTime lastVerifiedAt;
    private String notes;
}

