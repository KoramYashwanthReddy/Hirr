package com.hyrrapp.modules.referral.superadmin.governance.dualcontrol.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Detailed dossier of a privileged action approval request, containing full payload and decision history.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PrivilegedActionDetailDto {

    private PrivilegedActionApprovalRequestDto request;

    @Builder.Default
    private List<DecisionHistoryItemDto> decisionHistory = new ArrayList<>();
}

