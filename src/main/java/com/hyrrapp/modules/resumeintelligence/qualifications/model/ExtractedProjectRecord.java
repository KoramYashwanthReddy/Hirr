package com.hyrrapp.modules.resumeintelligence.qualifications.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministically extracted technical, academic, or personal project record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedProjectRecord {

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
    private String rawText;
    private String sourceSection;
    private int startLine;
    private int endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

