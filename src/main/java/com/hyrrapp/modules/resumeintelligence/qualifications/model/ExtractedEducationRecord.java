package com.hyrrapp.modules.resumeintelligence.qualifications.model;

import com.hyrrapp.modules.resumeintelligence.qualifications.enums.DegreeType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministically extracted academic education record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedEducationRecord {

    private String qualification;
    private DegreeType degreeType;
    private String fieldOfStudy;
    private String institution;
    private String location;
    private String startDate;
    private String endDate;
    private String graduationDate;
    private boolean isCurrent;
    private String rawDateText;
    private String grade;
    private String distinctions;
    private String description;
    private String rawText;
    private String sourceSection;
    private int startLine;
    private int endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

