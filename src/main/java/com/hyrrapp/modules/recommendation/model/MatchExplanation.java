package com.hyrrapp.modules.recommendation.model;

import com.hyrrapp.modules.recommendation.enums.ExplanationType;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Structured, natural-language explanation backing recommendation transparency.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatchExplanation {

    private ExplanationType type;
    private String summary;

    @Builder.Default
    private List<String> highlights = new ArrayList<>();

    private Integer weightPercentage;
}
