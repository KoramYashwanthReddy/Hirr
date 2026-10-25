package com.hyrrapp.company.dto;

import com.hyrrapp.company.entity.Company;
import com.hyrrapp.company.entity.CompanyMember;
import com.hyrrapp.company.entity.CompanyRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;

public class CompanyDtos {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CreateCompanyRequest {
        @NotBlank(message = "Company name is required")
        private String name;

        @NotBlank(message = "Company domain is required")
        private String domain;

        private String website;
        private String industry;
        private String companySize;
        private String email;
        private String phone;
        private String address;
        private String country;
        private String state;
        private String city;
        private String postalCode;
        private String description;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class UpdateCompanyProfileRequest {
        private String name;
        private String website;
        private String logoUrl;
        private String industry;
        private String companySize;
        private String email;
        private String phone;
        private String address;
        private String country;
        private String state;
        private String city;
        private String postalCode;
        private String description;
        private String primaryBrandColor;
        private String secondaryBrandColor;
        private String legalRegisteredName;
        private String businessRegistrationNo;
        private String taxIdEin;
        private Integer foundedYear;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CompanyResponse {
        private Long id;
        private String name;
        private String domain;
        private String website;
        private String logoUrl;
        private String industry;
        private String companySize;
        private String email;
        private String phone;
        private String address;
        private String country;
        private String state;
        private String city;
        private String postalCode;
        private String description;
        private String status;
        private String verificationStatus;
        private String primaryBrandColor;
        private String secondaryBrandColor;
        private String legalRegisteredName;
        private String businessRegistrationNo;
        private String taxIdEin;
        private Integer foundedYear;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;

        public static CompanyResponse fromEntity(Company entity) {
            return CompanyResponse.builder()
                    .id(entity.getId())
                    .name(entity.getName())
                    .domain(entity.getDomain())
                    .website(entity.getWebsite())
                    .logoUrl(entity.getLogoUrl())
                    .industry(entity.getIndustry())
                    .companySize(entity.getCompanySize())
                    .email(entity.getEmail())
                    .phone(entity.getPhone())
                    .address(entity.getAddress())
                    .country(entity.getCountry())
                    .state(entity.getState())
                    .city(entity.getCity())
                    .postalCode(entity.getPostalCode())
                    .description(entity.getDescription())
                    .status(entity.getStatus())
                    .verificationStatus(entity.getVerificationStatus())
                    .primaryBrandColor(entity.getPrimaryBrandColor())
                    .secondaryBrandColor(entity.getSecondaryBrandColor())
                    .legalRegisteredName(entity.getLegalRegisteredName())
                    .businessRegistrationNo(entity.getBusinessRegistrationNo())
                    .taxIdEin(entity.getTaxIdEin())
                    .foundedYear(entity.getFoundedYear())
                    .createdAt(entity.getCreatedAt())
                    .updatedAt(entity.getUpdatedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CompanyMemberResponse {
        private Long id;
        private Long companyId;
        private Long userId;
        private CompanyRole role;
        private String status;
        private String department;
        private String jobTitle;
        private LocalDateTime joinedAt;

        public static CompanyMemberResponse fromEntity(CompanyMember member) {
            return CompanyMemberResponse.builder()
                    .id(member.getId())
                    .companyId(member.getCompanyId())
                    .userId(member.getUserId())
                    .role(member.getRole())
                    .status(member.getStatus())
                    .department(member.getDepartment())
                    .jobTitle(member.getJobTitle())
                    .joinedAt(member.getJoinedAt())
                    .build();
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InviteMemberRequest {
        @NotBlank(message = "Invitee email is required")
        private String email;

        @NotNull(message = "Role is required")
        private CompanyRole role;

        private String department;
        private String jobTitle;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InvitationResponse {
        private Long id;
        private Long companyId;
        private String email;
        private CompanyRole role;
        private String status;
        private LocalDateTime expiresAt;
        private LocalDateTime createdAt;
        private String invitationToken;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OwnershipTransferRequest {
        @NotNull(message = "New owner user ID is required")
        private Long newOwnerUserId;
    }
}
