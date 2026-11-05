package com.hyrrapp.search.personalization.dto;

import lombok.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Result of evaluating personalization adjustments on a single search result (Module 71).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PersonalizationBoostResult implements Serializable {

    private double baselineScore;
    private double boostAmount;
    private double effectiveScore;

    @Builder.Default
    private List<String> matchReasons = new ArrayList<>();

    @Builder.Default
    private List<String> suppressedPreferences = new ArrayList<>();
}

