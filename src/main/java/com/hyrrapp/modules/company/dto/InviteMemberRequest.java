package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.CompanyRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InviteMemberRequest {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    private String email;

    private String fullName;
    private String firstName;
    private String lastName;

    @NotNull(message = "Role is required")
    private CompanyRole role;

    private String department;
    private String accessType;
    private List<String> permissions;
    private String personalMessage;
    private Integer expiresInDays;
    private Boolean sendEmailNotification;
    private String phone;
    private String location;
}
