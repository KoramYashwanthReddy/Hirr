package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationPipelineSummaryResponse {

    private long applied;
    private long screening;
    private long interview;
    private long offer;
    private long rejected;
    private long withdrawn;
    private long total;
}
