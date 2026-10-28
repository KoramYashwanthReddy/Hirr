package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Public, verified employer transparency DTO containing canonical company metadata.
 * Strictly excludes internal recruiter contacts, risk scores, tax identifiers, or private tenant data.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EmployerTransparencyDto implements java.io.Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String name;
    private String domain;
    private String website;
    private String logoUrl;
    private String logoText;
    private String industry;
    private String companySize;
    private String headquarters;
    private String description;
    private Boolean isVerified;
    private String verificationStatus;
    private String verificationBadgeText;
    private String publicProfileUrl;
    private Integer foundedYear;
    private Integer activeJobsCount;
}
