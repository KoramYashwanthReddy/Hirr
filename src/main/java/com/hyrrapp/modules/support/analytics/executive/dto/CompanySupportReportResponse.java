package com.hyrrapp.modules.support.analytics.executive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanySupportReportResponse {

    private String reportType;
    private String companyScope;
    private String reportingPeriod;
    private long totalRecords;
    private int page;
    private int size;
    private int totalPages;
    private List<String> headers;
    private List<List<String>> rows;
    private Instant generatedAt;
}

