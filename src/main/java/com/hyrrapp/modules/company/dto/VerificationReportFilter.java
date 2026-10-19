package com.hyrrapp.modules.company.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationReportFilter {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    private VerificationCaseStatus status;

    private VerificationStageType stage;

    private Long companyId;

    private Long reviewerId;

    private String search;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;

    @Builder.Default
    private String sortBy = "submittedAt";

    @Builder.Default
    private String sortDir = "DESC";

    @JsonIgnore
    public LocalDateTime getEffectiveStartDateTime() {
        if (startDate != null) {
            return startDate.atStartOfDay();
        }
        // Default to 30 days prior
        return LocalDate.now().minusDays(30).atStartOfDay();
    }

    @JsonIgnore
    public LocalDateTime getEffectiveEndDateTime() {
        if (endDate != null) {
            return endDate.atTime(LocalTime.MAX);
        }
        return LocalDate.now().atTime(LocalTime.MAX);
    }

    @JsonIgnore
    public void validateFilter() {
        if (startDate != null && endDate != null && startDate.isAfter(endDate)) {
            throw new com.hyrrapp.common.exception.BadRequestException("startDate cannot be after endDate");
        }
        if (search != null && search.length() > 100) {
            throw new com.hyrrapp.common.exception.BadRequestException("Search query cannot exceed 100 characters");
        }
    }
}
