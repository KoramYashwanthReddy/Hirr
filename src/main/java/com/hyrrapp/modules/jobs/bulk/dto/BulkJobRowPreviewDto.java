package com.hyrrapp.modules.jobs.bulk.dto;

import com.hyrrapp.modules.jobs.bulk.enums.BulkRowStatus;
import com.hyrrapp.modules.jobs.bulk.enums.DuplicateMatchLevel;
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
public class BulkJobRowPreviewDto {
    private int rowNumber;
    private String title;
    private String department;
    private String location;
    private String workMode;
    private String employmentType;
    private String experienceLevel;
    private Integer openingsCount;
    private String salaryRange;
    private String skills;
    private String description;
    private BulkRowStatus status;
    @Builder.Default
    private DuplicateMatchLevel duplicateMatchLevel = DuplicateMatchLevel.NONE;
    private String duplicateReason;
    @Builder.Default
    private List<String> errors = new ArrayList<>();
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}
