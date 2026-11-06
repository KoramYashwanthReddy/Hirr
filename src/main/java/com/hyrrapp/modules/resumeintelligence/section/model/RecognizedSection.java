package com.hyrrapp.modules.resumeintelligence.section.model;

import com.hyrrapp.modules.resumeintelligence.section.enums.HeadingMatchType;
import com.hyrrapp.modules.resumeintelligence.section.enums.SectionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Encapsulates a recognized, segmented section of a candidate resume.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecognizedSection {

    private int orderIndex;
    private SectionType sectionType;
    private String originalHeading;
    private String normalizedHeading;
    private String content;
    private int lineCount;
    private int startLine;
    private int endLine;
    private HeadingMatchType matchType;
    private String confidenceReason;
}

