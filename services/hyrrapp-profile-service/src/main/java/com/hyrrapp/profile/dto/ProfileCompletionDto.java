package com.hyrrapp.profile.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProfileCompletionDto {
    private Long userId;
    private int completionPercentage;
    private List<String> completedSections;
    private List<String> missingSections;
    private String nextRecommendedAction;
}
