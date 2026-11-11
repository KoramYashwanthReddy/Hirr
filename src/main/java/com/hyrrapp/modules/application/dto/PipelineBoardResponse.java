package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PipelineBoardResponse {

    private Long companyId;
    private String companyName;
    private Long jobId;
    private String jobTitle;
    private Long totalApplications;
    private int page;
    private int pageSize;
    private int totalPages;
    private boolean hasNext;

    // Direct compatibility fields matching recruiter frontend expectations
    @Builder.Default
    private List<String> stages = new ArrayList<>();

    @Builder.Default
    private List<PipelineCandidateCardDto> candidates = new ArrayList<>();

    // Rich Kanban columns grouped by stage
    @Builder.Default
    private List<PipelineStageColumnDto> columns = new ArrayList<>();

    // Summary counts per stage
    @Builder.Default
    private Map<String, Long> summary = new LinkedHashMap<>();
}
