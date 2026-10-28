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
public class BulkJobRowResultDto {
    private int rowNumber;
    private String jobTitle;
    private BulkRowStatus status;
    private DuplicateMatchLevel duplicateMatchLevel;
    private String duplicateReason;
    private Long createdJobId;
    @Builder.Default
    private List<String> validationErrors = new ArrayList<>();
    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}
