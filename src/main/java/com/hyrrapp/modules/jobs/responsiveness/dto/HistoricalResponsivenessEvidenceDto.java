package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.responsiveness.enums.PublicDisplayMode;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceLevel;
import com.hyrrapp.modules.jobs.responsiveness.enums.ResponsivenessEvidenceSufficiency;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 37 & 38: Historical Responsiveness Evidence DTO.
 * Explicitly separates declared commitments from observed empirical track records.
 * Incorporates Module 38 unanswered application accounting and evidence sufficiency rules.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class HistoricalResponsivenessEvidenceDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Boolean hasSufficientEvidence;
    private ResponsivenessEvidenceLevel evidenceLevel;
    private String evidenceLevelLabel;
    private String evidenceDescription;

    // Volume breakdown
    private Integer totalApplicationsObserved;
    private Integer eligibleApplicationsCount;
    private Integer respondedApplicationsCount;
    private Integer unansweredApplicationsCount;
    private Integer withdrawnApplicationsCount;

    // Response rate & time metrics
    private Double historicalResponseRatePct;
    private Double medianResponseDays;
    private Double medianResponseHours;
    private Double averageResponseDays;
    private Double averageResponseHours;
    private Double complianceRatePct;
    private Integer observationPeriodDays;

    // Module 38 Evidence Sufficiency & Public Display Policy
    private ResponsivenessEvidenceSufficiency evidenceSufficiency;
    private PublicDisplayMode publicDisplayMode;
    private Boolean isPubliclyDisplayable;
    private String evidenceCaveatText;

    public Double getResponseRatePct() {
        return historicalResponseRatePct;
    }

    public static HistoricalResponsivenessEvidenceDto insufficient(int totalObserved, int periodDays) {
        return HistoricalResponsivenessEvidenceDto.builder()
                .hasSufficientEvidence(false)
                .evidenceLevel(ResponsivenessEvidenceLevel.INSUFFICIENT_DATA)
                .evidenceLevelLabel(ResponsivenessEvidenceLevel.INSUFFICIENT_DATA.getLabel())
                .evidenceDescription("Fewer than 3 applications observed in the last " + periodDays + " days (" + totalObserved + " observed). Insufficient evidence to establish reliable performance statistics.")
                .totalApplicationsObserved(totalObserved)
                .eligibleApplicationsCount(totalObserved)
                .respondedApplicationsCount(0)
                .unansweredApplicationsCount(totalObserved)
                .withdrawnApplicationsCount(0)
                .observationPeriodDays(periodDays)
                .evidenceSufficiency(ResponsivenessEvidenceSufficiency.fromSampleCount(totalObserved))
                .publicDisplayMode(PublicDisplayMode.SUPPRESSED)
                .isPubliclyDisplayable(false)
                .evidenceCaveatText("Sample size is below the statistical threshold (<3). Metrics are suppressed to protect candidate data integrity.")
                .build();
    }
}
