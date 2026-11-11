package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.CreditStatementPeriodType;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateCreditStatementRequest {

    private String walletReference;
    private Long companyId;

    @NotNull(message = "periodType is required")
    private CreditStatementPeriodType periodType;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime customStartDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime customEndDate;

    /**
     * Year and Month (e.g. 2026 and 10) if periodType is CALENDAR_MONTH.
     */
    private Integer year;
    private Integer month;

    private Boolean includeTransactions;
}

