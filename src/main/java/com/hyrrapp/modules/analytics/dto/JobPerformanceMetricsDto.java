package com.hyrrapp.modules.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPerformanceMetricsDto {
    private Long jobId;
    private String jobTitle;
    private String department;
    private String location;
    private String status;
    private long applicationsCount;
    private long screeningCount;
    private long interviewCount;
    private long offerCount;
    private long hiredCount;

    @Builder.Default
    private long viewsCount = 0;
    @Builder.Default
    private long savedCount = 0;

    @Builder.Default
    private BigDecimal conversionRate = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal interviewRate = BigDecimal.ZERO;
    @Builder.Default
    private BigDecimal viewToApplicationRate = BigDecimal.ZERO;

    private java.time.LocalDateTime publishedAt;
    private java.time.LocalDateTime expiresAt;
    private java.time.LocalDateTime closedAt;
}
