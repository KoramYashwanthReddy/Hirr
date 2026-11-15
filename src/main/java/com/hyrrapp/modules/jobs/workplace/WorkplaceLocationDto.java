package com.hyrrapp.modules.jobs.workplace;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Standardized Workplace Location DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class WorkplaceLocationDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long locationId;
    private String rawLocation;
    private String city;
    private String state;
    private String country;
    private String postalCode;
    private String addressLine;
    private String remoteEligibility; // e.g. "Worldwide", "India Only", "US/Canada Only"
    private String formattedDisplay;
}

