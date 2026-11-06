package com.hyrrapp.modules.resumeintelligence.qualifications.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedCertificationRecord;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExtractedCertificationRecordDto {

    private String name;
    private String issuingOrganization;
    private String issueDate;
    private String expirationDate;
    private String rawDateText;
    private String credentialId;
    private String credentialUrl;
    private String status;
    private String description;
    private String sourceSection;
    private Integer startLine;
    private Integer endLine;

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    public static ExtractedCertificationRecordDto fromModel(ExtractedCertificationRecord model) {
        if (model == null) return null;
        return ExtractedCertificationRecordDto.builder()
                .name(model.getName())
                .issuingOrganization(model.getIssuingOrganization())
                .issueDate(model.getIssueDate())
                .expirationDate(model.getExpirationDate())
                .rawDateText(model.getRawDateText())
                .credentialId(model.getCredentialId())
                .credentialUrl(model.getCredentialUrl())
                .status(model.getStatus())
                .description(model.getDescription())
                .sourceSection(model.getSourceSection())
                .startLine(model.getStartLine())
                .endLine(model.getEndLine())
                .warnings(model.getWarnings() != null ? model.getWarnings() : new ArrayList<>())
                .build();
    }
}

