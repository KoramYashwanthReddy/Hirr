package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.PublicInvitationValidationResponse;
import com.hyrrapp.modules.company.entity.CompanyInvitation;
import com.hyrrapp.modules.company.entity.InvitationStatus;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.Optional;

import org.springframework.transaction.annotation.Transactional;

@RestController
@RequestMapping("/api/invitations")
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PublicInvitationController {

    private final CompanyInvitationRepository invitationRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository memberRepository;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMMM dd, yyyy");

    @GetMapping("/{token}/validate")
    @Transactional
    public ResponseEntity<ApiResponse<PublicInvitationValidationResponse>> validateInvitationToken(@PathVariable String token) {
        Optional<CompanyInvitation> invitationOpt = invitationRepository.findByToken(token);
        if (invitationOpt.isEmpty()) {
            PublicInvitationValidationResponse response = PublicInvitationValidationResponse.builder()
                    .valid(false)
                    .invitationToken(token)
                    .statusMessage("This invitation could not be verified. Token is invalid or does not exist.")
                    .build();
            return ResponseEntity.ok(ApiResponse.success("Invitation validation checked", response));
        }

        CompanyInvitation invitation = invitationOpt.get();

        if (invitation.getStatus() == InvitationStatus.EXPIRED || invitation.isExpired()) {
            if (invitation.getStatus() == InvitationStatus.PENDING) {
                invitation.setStatus(InvitationStatus.EXPIRED);
                invitationRepository.save(invitation);
            }
            PublicInvitationValidationResponse response = PublicInvitationValidationResponse.builder()
                    .valid(false)
                    .invitationToken(token)
                    .companyName(invitation.getCompany() != null ? invitation.getCompany().getName() : "Organization")
                    .invitedEmail(invitation.getEmail())
                    .role(invitation.getRole())
                    .roleDisplayName(invitation.getRole() != null ? invitation.getRole().getDisplayName() : "")
                    .statusMessage("This invitation has expired. Please contact your company administrator to request a new invitation.")
                    .build();
            return ResponseEntity.ok(ApiResponse.success("Invitation has expired", response));
        }

        if (invitation.getStatus() == InvitationStatus.REVOKED) {
            PublicInvitationValidationResponse response = PublicInvitationValidationResponse.builder()
                    .valid(false)
                    .invitationToken(token)
                    .companyName(invitation.getCompany() != null ? invitation.getCompany().getName() : "Organization")
                    .invitedEmail(invitation.getEmail())
                    .role(invitation.getRole())
                    .roleDisplayName(invitation.getRole() != null ? invitation.getRole().getDisplayName() : "")
                    .statusMessage("This invitation is no longer active.")
                    .build();
            return ResponseEntity.ok(ApiResponse.success("Invitation was revoked", response));
        }

        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            PublicInvitationValidationResponse response = PublicInvitationValidationResponse.builder()
                    .valid(false)
                    .invitationToken(token)
                    .companyName(invitation.getCompany() != null ? invitation.getCompany().getName() : "Organization")
                    .invitedEmail(invitation.getEmail())
                    .role(invitation.getRole())
                    .roleDisplayName(invitation.getRole() != null ? invitation.getRole().getDisplayName() : "")
                    .statusMessage("This invitation has already been accepted.")
                    .build();
            return ResponseEntity.ok(ApiResponse.success("Invitation already accepted", response));
        }

        // Active PENDING invitation
        boolean userExists = userRepository.findByEmail(invitation.getEmail().trim().toLowerCase()).isPresent();
        boolean isAlreadyMember = false;
        if (userExists) {
            Long userId = userRepository.findByEmail(invitation.getEmail().trim().toLowerCase()).get().getId();
            isAlreadyMember = memberRepository.existsByCompanyIdAndUserId(invitation.getCompany().getId(), userId);
        }

        String inviterName = "Company Administrator";
        if (invitation.getInvitedBy() != null) {
            if (invitation.getInvitedBy().getName() != null && !invitation.getInvitedBy().getName().isBlank()) {
                inviterName = invitation.getInvitedBy().getName();
            } else if (invitation.getInvitedBy().getEmail() != null) {
                inviterName = invitation.getInvitedBy().getEmail();
            }
        }

        String expFormatted = invitation.getExpiresAt() != null ? invitation.getExpiresAt().format(DATE_FORMATTER) : "N/A";

        var company = invitation.getCompany();
        String companyName = company != null ? company.getName() : "Organization";
        String companyDomain = company != null && company.getDomain() != null ? company.getDomain() : "";
        String companyLogoUrl = company != null ? company.getLogoUrl() : null;
        String companyDescription = company != null ? company.getDescription() : null;
        String companyIndustry = company != null ? company.getIndustry() : null;
        Integer jobsCount = company != null && company.getJobsCount() != null ? company.getJobsCount() : 0;

        PublicInvitationValidationResponse response = PublicInvitationValidationResponse.builder()
                .valid(true)
                .invitationToken(token)
                .companyId(company != null ? company.getId() : null)
                .companyName(companyName)
                .companyDomain(companyDomain)
                .companyLogoUrl(companyLogoUrl)
                .companyDescription(companyDescription)
                .companyIndustry(companyIndustry)
                .jobsCount(jobsCount)
                .invitedEmail(invitation.getEmail())
                .fullName(invitation.getFullName())
                .department(invitation.getDepartment() != null ? invitation.getDepartment() : "General")
                .role(invitation.getRole())
                .roleDisplayName(invitation.getRole() != null ? invitation.getRole().getDisplayName() : "")
                .invitedByName(inviterName)
                .expiresAt(invitation.getExpiresAt())
                .expiresAtFormatted(expFormatted)
                .requiresAccountCreation(!userExists)
                .isAlreadyMember(isAlreadyMember)
                .statusMessage("Invitation valid")
                .build();

        return ResponseEntity.ok(ApiResponse.success("Invitation validated successfully", response));
    }
}
