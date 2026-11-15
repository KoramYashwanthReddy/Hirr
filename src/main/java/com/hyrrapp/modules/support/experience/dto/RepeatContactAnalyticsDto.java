package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RepeatContactAnalyticsDto {
    private Long eligibleCustomerContacts;
    private Long classifiedRepeatContacts;
    private Double repeatContactRate; // (classified / eligible) * 100
    private Double averageElapsedHours;
    private Long confirmedResolutionFailures;
    private Map<String, Long> matchingMethodDistribution;
    private Map<String, Long> confidenceDistribution;
    private Map<String, Long> categoryDistribution;
    private Boolean insufficientData;
}

