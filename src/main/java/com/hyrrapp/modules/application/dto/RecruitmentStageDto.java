package com.hyrrapp.modules.application.dto;

import com.hyrrapp.modules.application.entity.RecruitmentStage;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruitmentStageDto {

    private Long id;
    private Long companyId;
    private Long jobId;
    private String stageCode;
    private String stageName;
    private String description;
    private Integer displayOrder;
    private Boolean isActive;
    private Boolean isTerminal;
    private String colorCode;
    private Long applicationCount;

    public static RecruitmentStageDto fromEntity(RecruitmentStage stage) {
        if (stage == null) return null;
        return RecruitmentStageDto.builder()
                .id(stage.getId())
                .companyId(stage.getCompanyId())
                .jobId(stage.getJobId())
                .stageCode(stage.getStageCode())
                .stageName(stage.getStageName())
                .description(stage.getDescription())
                .displayOrder(stage.getDisplayOrder())
                .isActive(stage.getIsActive())
                .isTerminal(stage.getIsTerminal())
                .colorCode(stage.getColorCode())
                .build();
    }
}
