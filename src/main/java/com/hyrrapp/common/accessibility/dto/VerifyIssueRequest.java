package com.hyrrapp.common.accessibility.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerifyIssueRequest {
    private String verifiedBy;

    @Builder.Default
    private String verificationMethod = "SCREEN_READER_NVDA";

    private String verificationNotes;
}

