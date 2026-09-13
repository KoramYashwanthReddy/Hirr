package com.hyrrapp.modules.superadmin.dto.systemhealth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosticSuiteResponseDto {
    private int totalChecks;
    private int passedChecks;
    private int progressPct;
    private String statusMessage;
    private List<DiagnosticCheckResultDto> results;
}
