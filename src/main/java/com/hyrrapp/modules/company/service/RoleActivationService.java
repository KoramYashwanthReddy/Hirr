package com.hyrrapp.modules.company.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.RoleActivationProfileRepository;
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

    private final RoleActivationProfileRepository activationRepository;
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
        CompanyInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent invitation token"));

        // If already accepted, return existing completed profile if the authenticated user is the recipient
        if (invitation.getStatus() == InvitationStatus.ACCEPTED) {
            if (currentUser.getEmail() != null && currentUser.getEmail().equalsIgnoreCase(invitation.getEmail())) {
                Optional<RoleActivationProfile> existingProfile = activationRepository.findByInvitationId(invitation.getId());
                if (existingProfile.isPresent()) {
                    log.info("Invitation {} was already accepted by user {}. Returning existing activation profile.", invitation.getId(), currentUser.getEmail());
                    return mapToResponse(existingProfile.get());
                }
            }
            throw new BadRequestException("Invitation is no longer active (Status: ACCEPTED). Your workspace role has already been activated.");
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
        if (!currentUser.getEmail().equalsIgnoreCase(invitation.getEmail())) {
            throw new BadRequestException("This invitation was issued for " + invitation.getEmail() +
                    ". You are signed in as " + currentUser.getEmail() + ". Please switch accounts to accept.");
        }

        Company company = invitation.getCompany();

        RoleActivationProfile profile = activationRepository.findByInvitationId(invitation.getId())
                .orElseGet(() -> {
                    Map<String, Object> initialData = new HashMap<>();
                    initialData.put("jobTitle", invitation.getFullName() != null ? invitation.getFullName() : "");
                    initialData.put("department", invitation.getDepartment() != null ? invitation.getDepartment() : "");

                    String jsonStr = "";
                    try {
                        jsonStr = objectMapper.writeValueAsString(initialData);
                    } catch (Exception e) {
                        log.error("Failed to serialize initial role data", e);
                    }

                    RoleActivationProfile newProfile = RoleActivationProfile.builder()
                            .user(currentUser)
                            .company(company)
                            .invitation(invitation)
                            .targetRole(invitation.getRole())
                            .status(ActivationStatus.IN_PROGRESS)
                            .currentStep(1)
                            .completionPercentage(25)
                            .roleData(jsonStr)
                            .verified(false)
                            .build();

                    auditLogService.logAction(currentUser.getId(), currentUser.getEmail(), company.getId(), company.getEmail(),
                            "ROLE_ACTIVATION_STARTED", "Started role activation workflow for role " + invitation.getRole());
                    activityLogService.logActivity(company.getId(), currentUser, "ROLE_ACTIVATION_STARTED",
                            "Role activation onboarding initiated for " + currentUser.getEmail(), null, currentUser.getEmail(), invitation.getRole().name());

                    return activationRepository.save(newProfile);
                });

        return mapToResponse(profile);
    }

    @Transactional(readOnly = true)
    public RoleActivationResponse getActivationProfile(Long activationId, User currentUser) {
        RoleActivationProfile profile = activationRepository.findById(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to access this role activation profile");
        }

        return mapToResponse(profile);
    }

    @Transactional
    public RoleActivationResponse updateActivationStep(Long activationId, UpdateActivationStepRequest request, User currentUser) {
        RoleActivationProfile profile = activationRepository.findById(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to update this role activation profile");
        }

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
        RoleActivationProfile profile = activationRepository.findById(activationId)
                .orElseThrow(() -> new ResourceNotFoundException("Role activation profile not found"));

        if (!profile.getUser().getId().equals(currentUser.getId())) {
            throw new UnauthorizedException("You are not authorized to confirm this role activation profile");
        }

        if (profile.getStatus() == ActivationStatus.COMPLETED) {
            throw new BadRequestException("Role activation has already been completed");
        }

        if (!Boolean.TRUE.equals(request.getConfirmationAccepted())) {
            throw new BadRequestException("You must confirm that the information provided is accurate before activation");
        }

        CompanyInvitation invitation = profile.getInvitation();
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BadRequestException("Invitation is no longer pending (Status: " + invitation.getStatus() + ")");
        }

        if (invitation.isExpired()) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BadRequestException("Invitation has expired. Activation failed.");
        }

        Company company = profile.getCompany();
        CompanyRole targetRole = profile.getTargetRole();
        Map<String, Object> roleData = parseRoleData(profile.getRoleData());

        String jobTitle = (String) roleData.getOrDefault("jobTitle", invitation.getDepartment());
        String dept = (String) roleData.getOrDefault("department", invitation.getDepartment());
        String linkedin = (String) roleData.getOrDefault("linkedinUrl", "");

        // 1. Create or update CompanyMember
        Optional<CompanyMember> existingMemberOpt = memberRepository.findByCompanyIdAndUserId(company.getId(), currentUser.getId());
        CompanyMember member;
        if (existingMemberOpt.isPresent()) {
            member = existingMemberOpt.get();
            if (member.getStatus() == CompanyMemberStatus.ACTIVE && member.getRole() == targetRole) {
                throw new BadRequestException("You are already an active " + targetRole.getDisplayName() + " in " + company.getName());
            }
            member.setRole(targetRole);
            member.setStatus(CompanyMemberStatus.ACTIVE);
            if (jobTitle != null && !jobTitle.isBlank()) member.setTitle(jobTitle);
            if (dept != null && !dept.isBlank()) member.setDepartment(dept);
            if (linkedin != null && !linkedin.isBlank()) member.setLinkedinUrl(linkedin);
            member.setJoinedAt(LocalDateTime.now());
            member.setLastActive(LocalDateTime.now());
            member = memberRepository.save(member);
        } else {
            member = CompanyMember.builder()
                    .company(company)
                    .user(currentUser)
                    .role(targetRole)
                    .status(CompanyMemberStatus.ACTIVE)
                    .invitedBy(invitation.getInvitedBy())
                    .department(dept != null ? dept : "General")
                    .title(jobTitle != null ? jobTitle : targetRole.getDisplayName())
                    .phone(currentUser.getPhone())
                    .linkedinUrl(linkedin)
                    .accessType(invitation.getAccessType() != null ? invitation.getAccessType() : "FULL")
                    .permissions(invitation.getPermissions())
                    .joinedAt(LocalDateTime.now())
                    .lastActive(LocalDateTime.now())
                    .build();
            member = memberRepository.save(member);

            company.setMembersCount((company.getMembersCount() != null ? company.getMembersCount() : 0) + 1);
            companyRepository.save(company);
        }

        // 2. Mark Invitation ACCEPTED
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        // 3. Mark Profile COMPLETED & VERIFIED
        profile.setStatus(ActivationStatus.COMPLETED);
        profile.setVerified(true);
        profile.setVerifiedAt(LocalDateTime.now());
        profile.setCompletionPercentage(100);
        activationRepository.save(profile);

        // 4. Also update global User role if currently default USER
        if (currentUser.getRole() == Role.USER) {
            Role platformRole = switch (targetRole) {
                case COMPANY_ADMIN -> Role.COMPANY_ADMIN;
                case RECRUITER -> Role.RECRUITER;
                case HIRING_MANAGER -> Role.HIRING_MANAGER;
                case INTERVIEWER -> Role.INTERVIEWER;
                default -> Role.USER;
            };
            currentUser.setRole(platformRole);
            userRepository.save(currentUser);
        }

        // 5. Log audit and activity events
        auditLogService.logAction(currentUser.getId(), currentUser.getEmail(), company.getId(), company.getEmail(),
                "ROLE_ACTIVATION_COMPLETED", "Activated role " + targetRole + " at company " + company.getName());
        activityLogService.logActivity(company.getId(), currentUser, "ROLE_ACTIVATION_COMPLETED",
                currentUser.getName() + " completed onboarding and activated role " + targetRole, null, currentUser.getEmail(), targetRole.name());

        // 6. Dispatch Notifications / Emails
        dispatchRoleActivationEmails(company, currentUser, targetRole, invitation.getInvitedBy());

        // 7. Generate active authentication token & redirect metadata
        UserPrincipal principal = UserPrincipal.create(currentUser);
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
