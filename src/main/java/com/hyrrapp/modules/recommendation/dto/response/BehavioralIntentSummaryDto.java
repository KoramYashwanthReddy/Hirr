package com.hyrrapp.modules.recommendation.dto.response;

import com.hyrrapp.modules.recommendation.enums.BehavioralIntent;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Concise behavioral intent summary highlighting intent classification and key triggering signals.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BehavioralIntentSummaryDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long userId;

    private BehavioralIntent primaryIntent;

    private BehavioralIntent secondaryIntent;

    private Integer confidence;

    private String explanation;

    @Builder.Default
    private List<String> keySignals = new ArrayList<>();

    private LocalDateTime calculatedAt;
}
