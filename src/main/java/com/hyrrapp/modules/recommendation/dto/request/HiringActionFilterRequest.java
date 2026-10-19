package com.hyrrapp.modules.recommendation.dto.request;

import com.hyrrapp.modules.recommendation.enums.HiringActionCategory;
import com.hyrrapp.modules.recommendation.enums.HiringActionPriority;
import com.hyrrapp.modules.recommendation.enums.HiringActionStatus;
import lombok.*;

/**
 * Filter criteria for discovering and paginating hiring action recommendations.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class HiringActionFilterRequest {

    private HiringActionPriority priority;
    private HiringActionCategory actionCategory;
    private HiringActionStatus status;
    private Long jobId;
    private Long candidateId;
    private String query;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 20;

    public String generateFilterHash() {
        return "p=" + (priority != null ? priority.name() : "all") +
                "&c=" + (actionCategory != null ? actionCategory.name() : "all") +
                "&s=" + (status != null ? status.name() : "all") +
                "&j=" + (jobId != null ? jobId : "all") +
                "&u=" + (candidateId != null ? candidateId : "all") +
                "&q=" + (query != null ? query.trim().toLowerCase() : "none");
    }
}
