package com.hyrrapp.modules.billing.reconciliation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgingReportDto {
    private long under24HoursCount;
    private long oneToThreeDaysCount;
    private long threeToSevenDaysCount;
    private long overSevenDaysCount;
    private long oldestUnresolvedHours;
    private LocalDateTime generatedAt;
}
