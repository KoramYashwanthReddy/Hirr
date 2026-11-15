package com.hyrrapp.modules.jobs.features;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public, non-sensitive capability descriptor returned to client applications.
 * Conveys active UI feature capabilities without disclosing internal rollout percentages,
 * targeting rules, or administrative secrets.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustedJobSearchCapabilitiesDto {

    /**
     * Whether employer trust badges and verification evidence presentation are active.
     */
    private boolean verificationBadges;

    /**
     * Whether candidate-job match scoring, fit tier badges, and skills gap disclosures are active.
     */
    private boolean explainableMatch;

    /**
     * Whether employer response commitments, deadlines, and candidate timeline tracking are active.
     */
    private boolean responseCommitments;

    /**
     * Whether advanced multi-facet filters (salary range, workplace modes, applicant count) are active.
     */
    private boolean enhancedFilters;
}

