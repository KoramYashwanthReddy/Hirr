package com.hyrrapp.modules.support.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompareVersionsRequest {
    private int sourceVersion;
    private Integer targetVersion; // If null, compares against current working draft
}

