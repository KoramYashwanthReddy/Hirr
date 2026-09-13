package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SuperAdminReviewActionRequest {
    private String action; // APPROVE, REJECT, REQUEST_INFO, SUSPEND, REACTIVATE
    private String reason;
    private List<String> requestedInformationItems;
    private String internalNotes;
}
