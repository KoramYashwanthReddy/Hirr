package com.hyrrapp.modules.support.technical.troubleshooting.dto;

import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TroubleshootingSummaryDto {
    private long totalErrors;
    private long unresolvedErrors;
    private long associatedErrors;
    private long totalAttempts;
    private long activeAttempts;
    private long completedAttempts;
    private Map<String, Long> errorsByCategory;
    private Map<String, Long> attemptsByOutcome;
}

