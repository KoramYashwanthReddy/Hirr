package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.alignment.enums.AlignmentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Module 22: Certification requirement alignment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CertificationAlignmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String requiredCertification;
    @Builder.Default
    private List<String> candidateCertifications = new ArrayList<>();
    private AlignmentStatus status;
    private String rationale;
}

