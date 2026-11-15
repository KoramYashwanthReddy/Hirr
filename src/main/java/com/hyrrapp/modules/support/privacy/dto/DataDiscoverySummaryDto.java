package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DataDiscoverySummaryDto {

    private String subjectIdentifier;
    private String companyScope;
    private Integer totalMatchingRecords;
    private Integer supportTicketsCount;
    private Integer conversationsCount;
    private Integer attachmentsCount;
    private Integer feedbackRecordsCount;
    private Integer exportsCount;
    private Boolean isSubjectUnderLegalHold;
    private List<String> activeLegalHoldIds;
    private Map<String, Object> discoveryBreakdown;
    private List<String> candidateTicketIds;
}

