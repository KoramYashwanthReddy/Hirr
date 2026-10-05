package com.hyrrapp.modules.company.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrationSubmissionRequest {

    @Valid
    @NotNull(message = "Owner account information is required")
    private OwnerAccountRequest ownerAccount;

    @Valid
    @NotNull(message = "Company profile information is required")
    private CompanyProfileRequest companyProfile;

    @Valid
    @NotNull(message = "Business profile information is required")
    private BusinessProfileRequest businessProfile;

    @NotNull(message = "Authorization confirmation is required")
    @AssertTrue(message = "You must confirm that the information provided is accurate and that you are authorized to register this organization")
    private Boolean confirmedAuthorized;
}
