package com.hyrrapp.modules.superadmin.dto;

import jakarta.validation.constraints.Email;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateCompanyRequest {

    private String name;
    private String website;
    private String domain;
    private String industry;
    private String companySize;

    @Email(message = "Invalid email format")
    private String email;

    private String phone;
    private String address;
    private String country;
    private String state;
    private String city;
    private String description;
    private String contactPersonName;
    private String contactJobTitle;

    @Email(message = "Invalid contact email format")
    private String contactEmail;

    private String contactPhone;
    private Boolean sendDirectMessage;
    private String status;
    private String verification;
    private String adminNotes;
}
