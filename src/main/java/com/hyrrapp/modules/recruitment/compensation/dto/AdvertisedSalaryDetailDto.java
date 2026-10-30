package com.hyrrapp.modules.recruitment.compensation.dto;

import com.hyrrapp.modules.recruitment.compensation.enums.DataCompletenessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdvertisedSalaryDetailDto {

    private Long jobId;
    private String title;
    private String company;
    private Long companyId;
    private String location;
    private String workMode;
    private String employmentType;
    private String currency;
    private String payPeriod;
    private String compensationType;
    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String salaryRangeFormatted;
    private Boolean isSalaryDisclosed;
    private Boolean isSalaryNegotiable;
    private String benefits;
    private String status;
    private DataCompletenessLevel completeness;

    @Builder.Default
    private List<CompensationComponentDto> components = new ArrayList<>();

    private NormalizedCompensationDto normalized;

    private LocalDateTime publishedAt;
    private LocalDateTime updatedAt;
}

