package com.hyrrapp.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScreeningAssessmentItemDto {

    private Long id;
    private Long criterionItemId;
    private String criterionName;
    private String category;
    private Integer score;

    @Builder.Default
    private Boolean passed = true;

    private String notes;
}
