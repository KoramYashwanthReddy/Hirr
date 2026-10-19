package com.hyrrapp.modules.billing.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtendGracePeriodRequestDto {
    private Integer extendDays;
    private LocalDateTime newGracePeriodEndDate;
    private String reason;
}
