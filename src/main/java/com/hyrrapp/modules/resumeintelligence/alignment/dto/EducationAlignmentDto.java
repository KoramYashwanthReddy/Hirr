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
 * Module 22: Education requirement alignment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EducationAlignmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String requiredEducation;
    @Builder.Default
    private List<String> candidateDegrees = new ArrayList<>();
    private AlignmentStatus status;
    private String rationale;
}

