package com.hyrrapp.modules.recommendation.dto;

import com.hyrrapp.modules.recommendation.enums.InterestDimension;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Individual scored interest dimension entry with evidence count and timestamp.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DimensionScoreDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private InterestDimension dimension;
    private String key;
    private Integer score;
    private Integer evidenceCount;
    private LocalDateTime lastInteractionAt;
}
