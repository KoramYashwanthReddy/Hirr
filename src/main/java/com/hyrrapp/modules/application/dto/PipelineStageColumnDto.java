package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PipelineStageColumnDto {

    private String stageCode;
    private String stageName;
    private String colorCode;
    private Boolean isTerminal;
    private Integer displayOrder;
    private Integer count;
    @Builder.Default
    private List<PipelineCandidateCardDto> applications = new ArrayList<>();
}
