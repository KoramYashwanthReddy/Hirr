package com.hyrrapp.modules.billing.dto;

import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EntitlementReconciliationReportDto {
    private int totalSubscriptionsScanned;
    private int subscriptionsWithDiscrepancies;
    private int entitlementsRepaired;
    private List<String> details;
}
