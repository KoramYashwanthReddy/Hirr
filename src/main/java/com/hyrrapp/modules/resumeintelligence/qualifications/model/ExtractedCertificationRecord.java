package com.hyrrapp.modules.resumeintelligence.qualifications.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Deterministically extracted certification or professional credential record.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtractedCertificationRecord {

    private String name;
    private String issuingOrganization;
    private String issueDate;
    private String expirationDate;
    private String rawDateText;
    private String credentialId;
    private String credentialUrl;
    private String status;
    private String description;
    private String rawText;
    private String sourceSection;
    private int startLine;
    private int endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();
}

