package com.hyrrapp.modules.support.ticket.classification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClassificationSummaryDto {
    private int totalCategories;
    private int activeCategories;
    private int totalSubcategories;
    private int activeSubcategories;
    private int totalTags;
    private int activeTags;
    private int totalCustomFields;
    private int activeCustomFields;
    private List<String> securityInvariants;
}

