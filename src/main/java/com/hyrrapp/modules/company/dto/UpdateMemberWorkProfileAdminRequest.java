package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateMemberWorkProfileAdminRequest {

    private CompanyRole role;

    private CompanyMemberStatus status;

    @Size(max = 100, message = "Title must not exceed 100 characters")
    private String title;

    @Size(max = 100, message = "Department must not exceed 100 characters")
    private String department;

    private Long departmentId;

    @Size(max = 50, message = "Employment type must not exceed 50 characters")
    private String employmentType;

    @Email(message = "Invalid work email format")
    @Size(max = 150, message = "Work email must not exceed 150 characters")
    private String workEmail;

    @Size(max = 30, message = "Work phone must not exceed 30 characters")
    private String workPhone;

    @Size(max = 100, message = "Location must not exceed 100 characters")
    private String location;

    @Size(max = 50, message = "Time zone must not exceed 50 characters")
    private String timeZone;

    @Size(max = 2000, message = "About must not exceed 2000 characters")
    private String about;

    private Long reportsToMemberId;

    @Size(max = 30, message = "Access type must not exceed 30 characters")
    private String accessType;

    private List<@Size(max = 100, message = "Permission name must not exceed 100 characters") String> permissions;

    @Size(max = 255, message = "LinkedIn URL must not exceed 255 characters")
    private String linkedinUrl;

    @Size(max = 255, message = "Twitter URL must not exceed 255 characters")
    private String twitterUrl;

    @Size(max = 255, message = "GitHub URL must not exceed 255 characters")
    private String githubUrl;

    @Size(max = 255, message = "Website URL must not exceed 255 characters")
    private String websiteUrl;

    @Size(max = 100, message = "Experience must not exceed 100 characters")
    private String experience;

    private List<@Size(max = 50, message = "Skill name must not exceed 50 characters") String> skills;

    @Size(max = 100, message = "Emergency contact name must not exceed 100 characters")
    private String emergencyContactName;

    @Size(max = 30, message = "Emergency contact phone must not exceed 30 characters")
    private String emergencyContactPhone;

    @Size(max = 50, message = "Emergency contact relation must not exceed 50 characters")
    private String emergencyContactRelation;
}
