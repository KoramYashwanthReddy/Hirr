package com.hyrrapp.modules.support.discovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiscoveryValidationReportDto {
    private boolean valid;
    private int totalServicesChecked;
    private int totalRelationshipsChecked;
    private int unknownServicesCount;
    private int unauthenticatedRelationshipsCount;
    private int invalidTimeoutCount;
    private int arbitraryUrlVulnerabilitiesCount;
    private List<String> issues;
}

