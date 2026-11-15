package com.hyrrapp.modules.jobs.requirements;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized professional certification item.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobCertificationItemDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private Boolean isMandatory;
}

