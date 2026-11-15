package com.hyrrapp.modules.support.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GatewayRouteValidationReportDto {
    private boolean valid;
    private int totalRoutesChecked;
    private int passedChecks;
    private int warningCount;
    private int errorCount;
    private List<String> errorMessages;
    private List<String> warningMessages;
    private List<String> verifiedSafeguards;
}

