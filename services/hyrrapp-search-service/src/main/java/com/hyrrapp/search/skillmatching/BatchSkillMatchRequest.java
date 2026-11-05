package com.hyrrapp.search.skillmatching;

import lombok.*;

import java.util.List;

/**
 * Request payload for evaluating a job against multiple candidate profiles (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchSkillMatchRequest {

    private Long jobId;
    private List<Long> candidateIds;
}
