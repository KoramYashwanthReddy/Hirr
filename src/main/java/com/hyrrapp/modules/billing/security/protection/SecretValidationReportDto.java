package com.hyrrapp.modules.billing.security.protection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecretValidationReportDto {
    private boolean overallReady;
    private int totalSecrets;
    private int validCount;
    private int missingRequiredCount;
    private int weakDefaultCount;
    private int invalidCount;
    private LocalDateTime evaluationTimestamp;
    private List<SecretInventoryItemDto> items;
}
