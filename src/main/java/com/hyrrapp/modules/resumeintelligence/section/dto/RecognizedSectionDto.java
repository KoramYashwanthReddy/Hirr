package com.hyrrapp.modules.resumeintelligence.section.dto;

import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecognizedSectionDto {

    private int orderIndex;
    private SectionType sectionType;
    private String sectionTypeDisplay;
    private String originalHeading;
    private String normalizedHeading;
    private String content;
    private int lineCount;
    private int startLine;
    private int endLine;
    private HeadingMatchType matchType;
    private String matchTypeDescription;
    private String confidenceReason;

    public static RecognizedSectionDto fromModel(RecognizedSection section) {
        if (section == null) return null;
        return RecognizedSectionDto.builder()
                .orderIndex(section.getOrderIndex())
                .sectionType(section.getSectionType())
                .sectionTypeDisplay(section.getSectionType() != null ? section.getSectionType().getDisplayName() : null)
                .originalHeading(section.getOriginalHeading())
                .normalizedHeading(section.getNormalizedHeading())
                .content(section.getContent())
                .lineCount(section.getLineCount())
                .startLine(section.getStartLine())
                .endLine(section.getEndLine())
                .matchType(section.getMatchType())
                .matchTypeDescription(section.getMatchType() != null ? section.getMatchType().getDescription() : null)
                .confidenceReason(section.getConfidenceReason())
                .build();
    }
}

