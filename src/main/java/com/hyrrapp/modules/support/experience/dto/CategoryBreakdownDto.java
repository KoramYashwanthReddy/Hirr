package com.hyrrapp.modules.support.experience.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategoryBreakdownDto {
    private String category;
    private Double averageCsat;
    private Double averageCes;
    private Long feedbackCount;
    private Long repeatContactCount;
    private Double repeatContactRate;
}

