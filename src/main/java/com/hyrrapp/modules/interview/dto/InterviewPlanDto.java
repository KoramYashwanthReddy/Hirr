package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.enums.InterviewPlanStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewPlanDto {
    private Long id;
    private Long companyId;
    private Long jobId;
    private String name;
    private String description;
    private InterviewPlanStatus status;
    private Long createdByUserId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Builder.Default
    private List<InterviewPlanRoundDto> rounds = new ArrayList<>();
}

