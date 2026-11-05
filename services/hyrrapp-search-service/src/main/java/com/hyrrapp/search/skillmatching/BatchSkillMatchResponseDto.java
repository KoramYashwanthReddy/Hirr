package com.hyrrapp.search.skillmatching;

import lombok.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Response payload containing candidate skill matching rankings for a job (Module 66).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchSkillMatchResponseDto {

    private Long jobId;
    private String jobTitle;
    private int candidateCount;

    @Builder.Default
    private List<SkillMatchResponseDto> rankedCandidates = new ArrayList<>();
}
