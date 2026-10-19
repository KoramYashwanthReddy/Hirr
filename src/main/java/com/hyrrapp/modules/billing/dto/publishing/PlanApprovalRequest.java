package com.hyrrapp.modules.billing.dto.publishing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanApprovalRequest {
    private String notes;
}
