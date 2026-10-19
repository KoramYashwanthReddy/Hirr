package com.hyrrapp.modules.recommendation.dto.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewPrepFilterRequest {

    private String category;
    private String priority;
    private String status;

    @Builder.Default
    private int page = 0;

    @Builder.Default
    private int size = 10;
}
