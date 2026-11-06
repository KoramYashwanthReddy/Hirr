package com.hyrrapp.modules.resumeintelligence.qualifications.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedProjectRecord;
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
public class ExtractedProjectRecordDto {

    private String name;
    private String description;

    @Builder.Default
    private List<String> responsibilities = new ArrayList<>();

    @Builder.Default
    private List<String> technologies = new ArrayList<>();

    private String projectUrl;
    private String repositoryUrl;
    private String demoUrl;
    private String startDate;
    private String endDate;
    private String rawDateText;
    private String status;
    private String roleOrTeam;
    private String sourceSection;
    private Integer startLine;
    private Integer endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    public static ExtractedProjectRecordDto fromModel(ExtractedProjectRecord model) {
        if (model == null) return null;
        return ExtractedProjectRecordDto.builder()
                .name(model.getName())
                .description(model.getDescription())
                .responsibilities(model.getResponsibilities() != null ? model.getResponsibilities() : new ArrayList<>())
                .technologies(model.getTechnologies() != null ? model.getTechnologies() : new ArrayList<>())
                .projectUrl(model.getProjectUrl())
                .repositoryUrl(model.getRepositoryUrl())
                .demoUrl(model.getDemoUrl())
                .startDate(model.getStartDate())
                .endDate(model.getEndDate())
                .rawDateText(model.getRawDateText())
                .status(model.getStatus())
                .roleOrTeam(model.getRoleOrTeam())
                .sourceSection(model.getSourceSection())
                .startLine(model.getStartLine())
                .endLine(model.getEndLine())
                .warnings(model.getWarnings() != null ? model.getWarnings() : new ArrayList<>())
                .build();
    }
}

