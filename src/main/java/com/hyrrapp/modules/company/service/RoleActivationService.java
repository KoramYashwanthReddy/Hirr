package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.RoleActivationJsonStore;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class RoleActivationService {

    private final RoleActivationJsonStore activationRepository;
    private final CompanyInvitationRepository invitationRepository;
    private final CompanyMemberRepository memberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailService;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final SuperAdminAuditLogService auditLogService;
    private final CompanyActivityLogService activityLogService;

    @Transactional
    public RoleActivationResponse initiateActivation(String token, User currentUser) {
        requireActiveUser(currentUser);
        CompanyInvitation invitation = invitationRepository.findByTokenForUpdate(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent invitation token"));

        // Direct invitation acceptance creates the membership before onboarding starts.
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            requireAcceptedMembership(invitation, currentUser);
            RoleActivationProfile profile = activationRepository.findByInvitationId(invitation.getId())
                    .orElseGet(() -> createProfile(invitation, currentUser));
            verifyProfileBinding(profile, invitation, currentUser);
            return mapToResponse(profile);
        }

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BadRequestException("Invitation is no longer active (Status: " + invitation.getStatus() + ")");
        }

        if (invitation.isExpired()) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BadRequestException("Invitation has expired. Please request a new invitation from your company administrator.");
        }

        // Email verification match check
        if (!emailMatches(currentUser, invitation)) {
            throw new BadRequestException("This invitation was issued for " + invitation.getEmail() +
                    ". You are signed in as " + currentUser.getEmail() + ". Please switch accounts to accept.");
        }

        if (invitation.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Company ownership requires the ownership-transfer workflow");
        }

        Company company = invitation.getCompany();
        memberRepository.findByCompanyIdAndUserId(company.getId(), currentUser.getId()).ifPresent(member -> {
            Object pendingInvitationId = member.getActivationData().get("invitationId");
            if (member.getStatus() != CompanyMemberStatus.PENDING
                    || !Objects.equals(String.valueOf(pendingInvitationId), String.valueOf(invitation.getId()))) {
                throw new BadRequestException("This account is already a company member; use the member management workflow");
            }
        });

        RoleActivationProfile profile = activationRepository.findByInvitationId(invitation.getId())
                .orElseGet(() -> createProfile(invitation, currentUser));

        verifyProfileBinding(profile, invitation, currentUser);

        return mapToResponse(profile);
    }

    @Transactional(readOnly = true)
    public RoleActivationResponse getActivationProfile(Long activationId, User currentUser) {
        requireActiveUser(currentUser);
        RoleActivationProfile profile = activationRepository.findById(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to access this role activation profile");
        }

        return mapToResponse(profile);
    }

    @Transactional
    public RoleActivationResponse updateActivationStep(Long activationId, UpdateActivationStepRequest request, User currentUser) {
        requireActiveUser(currentUser);
        RoleActivationProfile profile = activationRepository.findByIdForUpdate(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to update this role activation profile");
        }

        verifyProfileBinding(profile, profile.getInvitation(), currentUser);
        requireCurrentInvitation(profile.getInvitation(), currentUser);

        if (profile.getStatus() == ActivationStatus.COMPLETED) {
            throw new BadRequestException("Role activation profile is already completed and activated");
        }

        // Update user entity identity details if supplied
        boolean userUpdated = false;
        if (request.getFirstName() != null && !request.getFirstName().isBlank()) {
            currentUser.setFirstName(request.getFirstName().trim());
            userUpdated = true;
        }
        if (request.getLastName() != null) {
            currentUser.setLastName(request.getLastName().trim());
            userUpdated = true;
        }
        if (userUpdated) {
            currentUser.setName((currentUser.getFirstName() + " " + currentUser.getLastName()).trim());
        }
        if (request.getPhone() != null) {
            currentUser.setPhone(request.getPhone().trim());
            userUpdated = true;
        }
        if (userUpdated) {
            userRepository.save(currentUser);
        }

        // Parse and merge JSON roleData
        Map<String, Object> existingData = parseRoleData(profile.getRoleData());
        if (request.getJobTitle() != null) existingData.put("jobTitle", request.getJobTitle().trim());
        if (request.getDepartment() != null) existingData.put("department", request.getDepartment().trim());
        if (request.getYearsOfExperience() != null) existingData.put("yearsOfExperience", request.getYearsOfExperience().trim());
        if (request.getLinkedinUrl() != null) existingData.put("linkedinUrl", request.getLinkedinUrl().trim());

        if (request.getRoleSpecificData() != null && !request.getRoleSpecificData().isEmpty()) {
            existingData.putAll(request.getRoleSpecificData());
        }

        try {
            profile.setRoleData(objectMapper.writeValueAsString(existingData));
        } catch (Exception e) {
            log.error("Error serializing role data JSON", e);
        }

        int step = request.getStep() != null ? request.getStep() : profile.getCurrentStep();
        profile.setCurrentStep(step);
        profile.setCompletionPercentage(Math.min(100, step * 25));

        if (step >= 4 && !Boolean.TRUE.equals(request.getIsDraft())) {
            profile.setStatus(ActivationStatus.READY_FOR_REVIEW);
        } else {
            profile.setStatus(ActivationStatus.IN_PROGRESS);
        }

        RoleActivationProfile saved = activationRepository.save(profile);
        auditLogService.logAction(currentUser.getId(), currentUser.getEmail(), profile.getCompany().getId(), profile.getCompany().getEmail(),
                "ROLE_ACTIVATION_UPDATED", "Updated activation step " + step + " for role " + profile.getTargetRole());

        return mapToResponse(saved);
    }

    @Transactional
    public Map<String, Object> confirmAndActivateRole(Long activationId, ConfirmActivationRequest request, User currentUser) {
        requireActiveUser(currentUser);
        RoleActivationProfile profile = activationRepository.findByIdForUpdate(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to confirm this role activation profile");
        }

        if (profile.getStatus() != ActivationStatus.READY_FOR_REVIEW) {
            throw new BadRequestException("Complete the activation steps before confirming the role");
        }

        if (!Boolean.TRUE.equals(request.getConfirmationAccepted())) {
            throw new BadRequestException("You must confirm that the information provided is accurate before activation");
        }

        CompanyInvitation invitation = invitationRepository.findByTokenForUpdate(profile.getInvitation().getToken())
                .orElseThrow(() -> new ResourceNotFoundException("Invitation no longer exists"));
        verifyProfileBinding(profile, invitation, currentUser);
        requireCurrentInvitation(invitation, currentUser);

        Company company = profile.getCompany();
        CompanyRole targetRole = profile.getTargetRole();
        Map<String, Object> roleData = parseRoleData(profile.getRoleData());

        String jobTitle = (String) roleData.getOrDefault("jobTitle", invitation.getDepartment());
        String dept = (String) roleData.getOrDefault("department", invitation.getDepartment());
        String linkedin = (String) roleData.getOrDefault("linkedinUrl", "");

        CompanyMember member;
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            // Direct acceptance already granted the scoped role. Onboarding must not grant it again.
            member = requireAcceptedMembership(invitation, currentUser);
        } else {
            member = memberRepository.findByCompanyIdAndUserId(company.getId(), currentUser.getId())
                    .filter(candidate -> candidate.getStatus() == CompanyMemberStatus.PENDING
                            && Objects.equals(String.valueOf(candidate.getActivationData().get("invitationId")),
                                    String.valueOf(invitation.getId())))
                    .orElseThrow(() -> new BadRequestException("Pending role activation membership is unavailable"));
            member.setRole(targetRole);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            member.setDepartment(dept != null ? dept : "General");
            member.setTitle(jobTitle != null ? jobTitle : targetRole.getDisplayName());
            member.setPhone(currentUser.getPhone());
            member.setLinkedinUrl(linkedin);
            member.setJoinedAt(LocalDateTime.now());
            member.setLastActive(LocalDateTime.now());
            member = memberRepository.save(member);

            company.setMembersCount((company.getMembersCount() != null ? company.getMembersCount() : 0) + 1);
            companyRepository.save(company);

            invitation.setStatus(InvitationStatus.ACCEPTED);
            invitationRepository.save(invitation);
        }

        // 3. Mark Profile COMPLETED & VERIFIED
        profile.setStatus(ActivationStatus.COMPLETED);
        profile.setVerified(true);
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setCompletionPercentage(100);
        activationRepository.save(profile);

        // 4. Keep company authority on the membership; the global identity role is unchanged.
        auditLogService.logAction(currentUser.getId(), currentUser.getEmail(), company.getId(), company.getEmail(),
                "ROLE_ACTIVATION_COMPLETED", "Activated role " + targetRole + " at company " + company.getName());
        activityLogService.logActivity(company.getId(), currentUser, "ROLE_ACTIVATION_COMPLETED",
                currentUser.getName() + " completed onboarding and activated role " + targetRole, null, currentUser.getEmail(), targetRole.name());

        // 5. Dispatch Notifications / Emails
        dispatchRoleActivationEmails(company, currentUser, targetRole, invitation.getInvitedBy());

        // 6. Include the new company membership in the issued principal.
        UserPrincipal principal = UserPrincipal.create(currentUser, memberRepository.findByUserId(currentUser.getId()), null);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        String jwtToken = tokenProvider.generateToken(authentication);

        String redirectUrl = getWorkspaceRedirectUrl(targetRole);

        Map<String, Object> result = new HashMap<>();
        result.put("token", jwtToken);
        result.put("membershipId", member.getId());
        result.put("companyId", company.getId());
        result.put("companyName", company.getName());
        result.put("role", targetRole.name());
        result.put("roleDisplayName", targetRole.getDisplayName());
        result.put("redirectUrl", redirectUrl);
        result.put("message", "Role " + targetRole.getDisplayName() + " at " + company.getName() + " successfully activated!");

        return result;
    }

    private void requireActiveUser(User user) {
        if (user == null || user.getId() == null || !user.isEnabled()) {
            throw new UnauthorizedException("An active invited account is required for role activation");
        }
    }

    private boolean emailMatches(User user, CompanyInvitation invitation) {
        return user.getEmail() != null && invitation.getEmail() != null
                && user.getEmail().trim().equalsIgnoreCase(invitation.getEmail().trim());
    }

    private RoleActivationProfile createProfile(CompanyInvitation invitation, User currentUser) {
        Company company = invitation.getCompany();
        Map<String, Object> initialData = new HashMap<>();
        initialData.put("jobTitle", invitation.getFullName() != null ? invitation.getFullName() : "");
        initialData.put("department", invitation.getDepartment() != null ? invitation.getDepartment() : "");
        String jsonStr;
        try {
            jsonStr = objectMapper.writeValueAsString(initialData);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to initialize role activation data", e);
        }
        RoleActivationProfile profile = RoleActivationProfile.builder()
                .user(currentUser).company(company).invitation(invitation).targetRole(invitation.getRole())
                .status(ActivationStatus.IN_PROGRESS).currentStep(1).completionPercentage(25)
                .roleData(jsonStr).verified(false).build();
        auditLogService.logAction(currentUser.getId(), currentUser.getEmail(), company.getId(), company.getEmail(),
                "ROLE_ACTIVATION_STARTED", "Started role activation workflow for role " + invitation.getRole());
        activityLogService.logActivity(company.getId(), currentUser, "ROLE_ACTIVATION_STARTED",
                "Role activation onboarding initiated for " + currentUser.getEmail(), null,
                currentUser.getEmail(), invitation.getRole().name());
        return activationRepository.save(profile);
    }

    private CompanyMember requireAcceptedMembership(CompanyInvitation invitation, User user) {
        if (!emailMatches(user, invitation) || invitation.getRole() == CompanyRole.COMPANY_OWNER
                || invitation.getCompany() == null) {
            throw new UnauthorizedException("Accepted invitation does not match the invited account");
        }
        return memberRepository.findByCompanyIdAndUserId(invitation.getCompany().getId(), user.getId())
                .filter(member -> member.getStatus() == CompanyMemberStatus.ACTIVE
                        && member.getRole() == invitation.getRole())
                .orElseThrow(() -> new UnauthorizedException("Accepted invitation has no matching active membership"));
    }

    private void verifyProfileBinding(RoleActivationProfile profile, CompanyInvitation invitation, User user) {
        if (profile == null || invitation == null || profile.getInvitation() == null
                || profile.getUser() == null || profile.getCompany() == null
                || invitation.getCompany() == null || invitation.getRole() == null
                || !Objects.equals(profile.getUser().getId(), user.getId())
                || !Objects.equals(profile.getInvitation().getId(), invitation.getId())
                || !Objects.equals(profile.getCompany().getId(), invitation.getCompany().getId())
                || profile.getTargetRole() != invitation.getRole()
                || !emailMatches(user, invitation)) {
            throw new UnauthorizedException("Role activation does not match the invitation and invited account");
        }
        if (invitation.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Company ownership requires the ownership-transfer workflow");
        }
    }

    private void requireCurrentInvitation(CompanyInvitation invitation, User user) {
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            requireAcceptedMembership(invitation, user);
        } else if (invitation.getStatus() != InvitationStatus.PENDING || invitation.isExpired()) {
            throw new BadRequestException("Invitation is no longer active");
        }
    }

    private String getWorkspaceRedirectUrl(CompanyRole role) {
        return switch (role) {
            case COMPANY_OWNER -> "/app/company-owner/dashboard/dashboard.html";
            case COMPANY_ADMIN -> "/app/company-admin/index.html";
            case RECRUITER -> "/app/recruiter/index.html";
            case HIRING_MANAGER -> "/app/hiring-manager/index.html";
            case INTERVIEWER -> "/app/interviewer/index.html";
        };
    }

    private void dispatchRoleActivationEmails(Company company, User user, CompanyRole role, User inviter) {
        // Confirmation email & notification to user
        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("firstName", user.getFirstName() != null ? user.getFirstName() : user.getEmail());
            vars.put("role", role.getDisplayName());
            vars.put("companyName", company.getName());
            vars.put("completionPercentage", 100);
            vars.put("dashboardUrl", "http://localhost:8080" + getWorkspaceRedirectUrl(role));
            vars.put("currentYear", LocalDateTime.now().getYear());

            SendEmailRequest userReq = SendEmailRequest.builder()
                    .userId(user.getId())
                    .recipientEmail(user.getEmail())
                    .recipientName(user.getName())
                    .emailType(EmailType.ROLE_ACTIVATED)
                    .templateVariables(vars)
                    .idempotencyKey("ROLE_ACTIVATED:" + user.getId() + ":" + company.getId())
                    .build();
            emailService.sendEmail(userReq);

            // In-App notification
            notificationService.createNotification(com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                    .userId(user.getId())
                    .type(com.hyrrapp.modules.notification.entity.NotificationType.ROLE_ACTIVATED)
                    .title("Role Activated")
                    .message("Your " + role.getDisplayName() + " role at " + company.getName() + " is now active.")
                    .build());
        } catch (Exception e) {
            log.warn("Failed to send ROLE_ACTIVATED email/notification to user: {}", e.getMessage());
        }

        // Notification email to inviter
        if (inviter != null && inviter.getEmail() != null) {
            try {
                Map<String, Object> vars2 = new HashMap<>();
                vars2.put("userName", user.getName() != null ? user.getName() : user.getEmail());
                vars2.put("email", user.getEmail());
                vars2.put("companyName", company.getName());
                vars2.put("role", role.getDisplayName());
                vars2.put("department", "Team");
                vars2.put("dashboardUrl", "http://localhost:8080/app/company-owner/organization/team-invitations/team-invitations.html");
                vars2.put("currentYear", LocalDateTime.now().getYear());

                SendEmailRequest inviterReq = SendEmailRequest.builder()
                        .userId(inviter.getId())
                        .recipientEmail(inviter.getEmail())
                        .recipientName(inviter.getName())
                        .emailType(EmailType.INVITATION_ACCEPTED)
                        .templateVariables(vars2)
                        .idempotencyKey("ROLE_ACTIVATED_INVITER:" + user.getId() + ":" + company.getId())
                        .build();
                emailService.sendEmail(inviterReq);
            } catch (Exception e) {
                log.warn("Failed to send Invitation Accepted email to inviter: {}", e.getMessage());
            }
        }
    }

    private Map<String, Object> parseRoleData(String json) {
        if (json == null || json.isBlank()) {
            return new HashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.error("Failed to parse roleData JSON", e);
            return new HashMap<>();
        }
    }

    private RoleActivationResponse mapToResponse(RoleActivationProfile profile) {
        User user = profile.getUser();
        Company company = profile.getCompany();
        Map<String, Object> dataMap = parseRoleData(profile.getRoleData());

        return RoleActivationResponse.builder()
                .activationId(profile.getId())
                .userId(user.getId())
                .userEmail(user.getEmail())
                .userName(user.getName())
                .phone(user.getPhone())
                .companyId(company.getId())
                .companyName(company.getName())
                .invitationId(profile.getInvitation().getId())
                .targetRole(profile.getTargetRole())
                .targetRoleDisplayName(profile.getTargetRole().getDisplayName())
                .status(profile.getStatus())
                .currentStep(profile.getCurrentStep())
                .completionPercentage(profile.getCompletionPercentage())
                .verified(profile.getVerified())
                .verifiedAt(profile.getVerifiedAt())
                .roleData(dataMap)
                .createdAt(profile.getCreatedAt())
                .updatedAt(profile.getUpdatedAt())
                .build();
    }
}
