package com.hyrrapp.modules.jobs.bulk.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BulkJobExportRequest {
    private Long companyId;
    private String status;
    private String department;
    private String location;
    private String employmentType;
    private String searchTerm;
    private LocalDate from;
    private LocalDate to;
    @Builder.Default
    private String format = "CSV";
}
