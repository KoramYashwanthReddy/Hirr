package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationDocumentType;
import com.hyrrapp.modules.company.entity.VerificationStageType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationStageCatalogDto {

    private int sequence;
    private VerificationStageType stageType;
    private String title;
    private String description;
    private String prerequisite;
    private String responsibleActor;
    private List<String> requiredInputs;
    private List<VerificationDocumentType> requiredEvidenceTypes;
    private String slaHours;
    private String reviewCriteria;
    private boolean automated;
}
