package com.hyrrapp.common.release.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RollbackEligibilityDto {
    private String sourceReleaseId;
    private String targetReleaseId;
    private String targetEnvironment;
    private boolean eligible;
    private boolean dbExpandContractCompatible;
    private String status;
    private String message;
    private String previousVersion;
}

