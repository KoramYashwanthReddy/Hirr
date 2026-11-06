package com.hyrrapp.modules.resumeintelligence.qualifications.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedEducationRecord;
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
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExtractedEducationRecordDto {

    private String qualification;
    private String degreeType;
    private String degreeTypeDisplay;
    private String fieldOfStudy;
    private String institution;
    private String location;
    private String startDate;
    private String endDate;
    private String graduationDate;
    private Boolean isCurrent;
    private String rawDateText;
    private String grade;
    private String distinctions;
    private String description;
    private String sourceSection;
    private Integer startLine;
    private Integer endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    public static ExtractedEducationRecordDto fromModel(ExtractedEducationRecord model) {
        if (model == null) return null;
        return ExtractedEducationRecordDto.builder()
                .qualification(model.getQualification())
                .degreeType(model.getDegreeType() != null ? model.getDegreeType().name() : null)
                .degreeTypeDisplay(model.getDegreeType() != null ? model.getDegreeType().getDisplayName() : null)
                .fieldOfStudy(model.getFieldOfStudy())
                .institution(model.getInstitution())
                .location(model.getLocation())
                .startDate(model.getStartDate())
                .endDate(model.getEndDate())
                .graduationDate(model.getGraduationDate())
                .isCurrent(model.isCurrent())
                .rawDateText(model.getRawDateText())
                .grade(model.getGrade())
                .distinctions(model.getDistinctions())
                .description(model.getDescription())
                .sourceSection(model.getSourceSection())
                .startLine(model.getStartLine())
                .endLine(model.getEndLine())
                .warnings(model.getWarnings() != null ? model.getWarnings() : new ArrayList<>())
                .build();
    }
}

