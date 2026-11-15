package com.hyrrapp.modules.jobs.requirements;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized single educational qualification item with degree taxonomy level.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobQualificationItemDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String degree;
    private QualificationLevel level;
    private Boolean isMandatory;
}

