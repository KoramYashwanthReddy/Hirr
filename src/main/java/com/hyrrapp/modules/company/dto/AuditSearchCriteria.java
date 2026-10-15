package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditSearchCriteria {

    private Long caseId;
    private Long companyId;
    private String category;
    private String stage;
    private String actorEmail;
    private String outcome;
    private Boolean onlyCompanyFacing;
    private LocalDateTime fromDate;
    private LocalDateTime toDate;
    @Builder.Default
    private int page = 0;
    @Builder.Default
    private int size = 20;
}
