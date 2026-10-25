package com.hyrrapp.applications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobSummaryDto {
    private Long id;
    private Long companyId;
    private String companyName;
    private String title;
    private String status;
    private String applicationDeadline;
    private Boolean requireResume;
    private Long dynamicFormId;
    private Integer formVersion;
    private Boolean isPublic;
}
