package com.hyrrapp.modules.jobs.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 32 Candidate-Safe Recruiter Representation.
 * Discloses only authorized professional credentials, company affiliation, and public display info.
 * Strictly excludes private phone numbers, personal identity documents, or internal access tokens.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobRecruiterDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private String title;
    private String companyName;
    private String authorizationStatus; // AUTHORIZED, PENDING_INVITATION, REVOKED, UNVERIFIED
    private String authorizationBadge;
    private Boolean isAuthorized;
    private String avatarUrl;
}

