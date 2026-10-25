package com.hyrrapp.modules.user.dto.governance;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileCompletionStatsResponse {
    private int averageCompletion;
    private long totalProfiles;
    private long completeProfiles; // 80%+
    private long intermediateProfiles; // 40-79%
    private long incompleteProfiles; // < 40%
    private Map<String, Long> sectionMissingCounts;
}
