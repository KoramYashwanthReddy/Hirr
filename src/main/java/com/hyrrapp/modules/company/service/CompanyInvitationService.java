package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.InvitationResponse;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.CompanyOnboardingRepository;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailType;
import com.hyrrapp.modules.email.service.EmailCommunicationService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyInvitationService {

    private final CompanyInvitationRepository invitationRepository;
    private final CompanyMemberRepository memberRepository;
    private final CompanyRepository companyRepository;
    private final CompanyOnboardingRepository onboardingRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;
    private final EmailCommunicationService emailService;
    private final com.hyrrapp.modules.notification.service.NotificationService notificationService;
    private final SuperAdminAuditLogService auditLogService;
    private final CompanyActivityLogService activityLogService;
    private final com.hyrrapp.modules.email.repository.EmailMessageRepository emailMessageRepository;

    private static final java.time.format.DateTimeFormatter DATE_FORMATTER = java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final java.time.format.DateTimeFormatter DATETIME_FORMATTER = java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, User inviter) {
        return createInvitation(companyId, email, role, null, null, "FULL", null, null, null, true, inviter);
    }

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, String fullName, String department, String accessType, List<String> permissions, User inviter) {
        return createInvitation(companyId, email, role, fullName, department, accessType, permissions, null, null, true, inviter);
    }

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, String fullName, String department, String accessType, List<String> permissions, String personalMessage, User inviter) {
        return createInvitation(companyId, email, role, fullName, department, accessType, permissions, personalMessage, null, true, inviter);
    }

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, String fullName, String department, String accessType, List<String> permissions, String personalMessage, Integer expiresInDays, Boolean sendEmailNotification, User inviter) {
        String normalizedEmail = email.trim().toLowerCase();

        // 1. RBAC check: Inviter must be COMPANY_OWNER, COMPANY_ADMIN, or Platform ADMIN / SUPER_ADMIN
        if (inviter.getRole() != Role.ADMIN && inviter.getRole() != Role.SUPER_ADMIN) {
            Optional<CompanyMember> inviterMemberOpt = memberRepository.findByCompanyIdAndUserId(companyId, inviter.getId());
            CompanyMember inviterMember;
            if (inviterMemberOpt.isEmpty()) {
                // Auto-resolve: if companyId passed from frontend is default/mismatched, check user's actual active company memberships!
                List<CompanyMember> userMemberships = memberRepository.findByUserId(inviter.getId());
                Optional<CompanyMember> ownerAdminMembership = userMemberships.stream()
                        .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE &&
                                (m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN))
                        .findFirst();
                if (ownerAdminMembership.isPresent()) {
                    inviterMember = ownerAdminMembership.get();
                    companyId = inviterMember.getCompany().getId();
                } else {
                    throw new org.springframework.security.access.AccessDeniedException("You are not an owner or admin of this organization");
                }
            } else {
                inviterMember = inviterMemberOpt.get();
            }

            if (inviterMember.getRole() != CompanyRole.COMPANY_OWNER && inviterMember.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new org.springframework.security.access.AccessDeniedException("Only organization owners and admins can invite team members");
            }
        }

        // 2. Strict Role Protection: Cannot invite platform ADMIN or COMPANY_OWNER via generic invitation
        if (role == CompanyRole.COMPANY_OWNER) {
            throw new BadRequestException("Cannot assign COMPANY_OWNER role via invitation. Use Ownership Transfer workflow instead.");
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        // 3. Check if user is already a member
        Optional<User> existingUser = userRepository.findByEmail(normalizedEmail);
        if (existingUser.isPresent() && memberRepository.existsByCompanyIdAndUserId(companyId, existingUser.get().getId())) {
            throw new BadRequestException("User with email '" + normalizedEmail + "' is already a member of this organization");
        }

        // Revoke all previous pending invitations for this email safely
        List<CompanyInvitation> existingPending = invitationRepository.findAllByCompanyIdAndEmailAndStatus(companyId, normalizedEmail, InvitationStatus.PENDING);
        for (CompanyInvitation existing : existingPending) {
            existing.setStatus(InvitationStatus.REVOKED);
            invitationRepository.save(existing);
        }

        String normAccessType = normalizeAccessType(accessType);
        List<String> normPermissions = normalizePermissions(permissions, role, normAccessType);
        String permsStr = normPermissions != null && !normPermissions.isEmpty() ? String.join(",", normPermissions) : null;

        String formattedName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : normalizedEmail.substring(0, normalizedEmail.indexOf('@'));
        int validDays = (expiresInDays != null && expiresInDays > 0) ? expiresInDays : 7;
        LocalDateTime calculatedExpiresAt = LocalDateTime.now().plusDays(validDays);

        // 4. Create Invitation Token & Entity
        String token = UUID.randomUUID().toString();
        CompanyInvitation invitation = CompanyInvitation.builder()
                .company(company)
                .email(normalizedEmail)
                .fullName(formattedName)
                .department(department != null && !department.isBlank() ? department.trim() : "General")
                .role(role)
                .accessType(normAccessType)
                .permissions(permsStr)
                .personalMessage(personalMessage != null ? personalMessage.trim() : null)
                .token(token)
                .status(InvitationStatus.PENDING)
                .invitedBy(inviter)
                .expiresAt(calculatedExpiresAt)
                .build();

        CompanyInvitation saved = invitationRepository.save(invitation);

        auditLogService.logAction(inviter.getId(), inviter.getEmail(), companyId, company.getEmail(), "INVITATION_CREATED", "Invited " + normalizedEmail + " as " + role + " to company " + company.getName());
        activityLogService.logActivity(companyId, inviter, "INVITATION_SENT", "Invitation sent to " + normalizedEmail + " as " + role, "Access: " + normAccessType + " (Expires in " + validDays + " days)", normalizedEmail, role.name());

        String finalCompanyName = company.getName();
        String finalInviterName = (inviter.getName() != null && !inviter.getName().isBlank()) ? inviter.getName().trim() : inviter.getEmail();
        String finalRoleDisplayName = role != null ? role.getDisplayName() : "TEAM_MEMBER";
        String finalExpDateStr = calculatedExpiresAt.format(DATE_FORMATTER);
        String finalDept = department != null && !department.isBlank() ? department.trim() : "General";
        String finalPersonalMsg = personalMessage != null ? personalMessage.trim() : "";
        Long invitationId = saved.getId();

        // Dispatch SMTP Email if notification enabled
        boolean shouldSendEmail = sendEmailNotification == null || Boolean.TRUE.equals(sendEmailNotification);
        if (shouldSendEmail) {
            java.util.concurrent.CompletableFuture.runAsync(() -> {
                try {
                    dispatchInvitationEmails(invitationId, finalCompanyName, finalInviterName, normalizedEmail, formattedName, finalDept, finalRoleDisplayName, finalExpDateStr, finalPersonalMsg, token);
                } catch (Exception ex) {
                    log.error("Async email dispatch failed for invitation {}: {}", invitationId, ex.getMessage());
                }
            });
        }

        return mapToResponse(saved);
    }

    public String normalizeAccessType(String accessType) {
        if (accessType == null || accessType.isBlank()) {
            return "FULL";
        }
        String clean = accessType.trim().toUpperCase();
        if (clean.contains("CUSTOM") || clean.contains("LIMITED")) {
            return "CUSTOM";
        }
        return "FULL";
    }

    public List<String> normalizePermissions(List<String> rawPermissions, CompanyRole role, String accessType) {
        if ("FULL".equalsIgnoreCase(accessType) || rawPermissions == null || rawPermissions.isEmpty()) {
            return getDefaultPermissionsForRole(role);
        }

        List<String> normalized = new ArrayList<>();
        for (String perm : rawPermissions) {
            if (perm == null || perm.isBlank()) continue;
            String p = perm.trim();
            String upper = p.toUpperCase().replace(" ", "_").replace("&", "").replace("__", "_");

            if (upper.contains("SCHEDULING") || upper.contains("SYNC")) normalized.add("INTERVIEW_SCHEDULING");
            else if (upper.contains("CONDUCTING")) normalized.add("CONDUCTING_INTERVIEWS");
            else if (upper.contains("SCORECARD") || upper.contains("NOTE")) normalized.add("SCORECARDS_NOTES");
            else if (upper.contains("TECHNICAL") || upper.contains("ASSESSMENT")) normalized.add("TECHNICAL_ASSESSMENTS");
            else if (upper.contains("PIPELINE")) normalized.add("CANDIDATE_PIPELINE");
            else if (upper.contains("SOURCING") || upper.contains("RESUME")) normalized.add("RESUME_SOURCING");
            else if (upper.contains("OFFER")) normalized.add("OFFER_MANAGEMENT");
            else if (upper.contains("JOB") || upper.contains("REQUISITION")) normalized.add("JOB_REQUISITIONS");
            else if (upper.contains("BILLING")) normalized.add("BILLING_CONTROL");
            else if (upper.contains("ORGANIZATION") || upper.contains("SETTING")) normalized.add("ORGANIZATION_SETTINGS");
            else if (upper.contains("TEAM") || upper.contains("PERMISSION")) normalized.add("TEAM_PERMISSIONS");
            else normalized.add(upper);
        }

        return normalized.isEmpty() ? getDefaultPermissionsForRole(role) : normalized.stream().distinct().collect(Collectors.toList());
    }

    public List<String> getDefaultPermissionsForRole(CompanyRole role) {
        if (role == null) return List.of("INTERVIEW_SCHEDULING", "CONDUCTING_INTERVIEWS");
        return switch (role) {
            case COMPANY_OWNER, COMPANY_ADMIN -> List.of(
                    "INTERVIEW_SCHEDULING", "CONDUCTING_INTERVIEWS", "SCORECARDS_NOTES", "TECHNICAL_ASSESSMENTS",
                    "CANDIDATE_PIPELINE", "RESUME_SOURCING", "OFFER_MANAGEMENT", "JOB_REQUISITIONS",
                    "BILLING_CONTROL", "ORGANIZATION_SETTINGS", "TEAM_PERMISSIONS"
            );
            case HIRING_MANAGER -> List.of(
                    "INTERVIEW_SCHEDULING", "CONDUCTING_INTERVIEWS", "SCORECARDS_NOTES", "TECHNICAL_ASSESSMENTS",
                    "CANDIDATE_PIPELINE", "JOB_REQUISITIONS"
            );
            case RECRUITER -> List.of(
                    "INTERVIEW_SCHEDULING", "CONDUCTING_INTERVIEWS", "SCORECARDS_NOTES",
                    "CANDIDATE_PIPELINE", "RESUME_SOURCING", "OFFER_MANAGEMENT"
            );
            case INTERVIEWER -> List.of(
                    "INTERVIEW_SCHEDULING", "CONDUCTING_INTERVIEWS", "SCORECARDS_NOTES", "TECHNICAL_ASSESSMENTS"
            );
        };
    }

    @Transactional
    public Map<String, Object> acceptInvitation(String token, String password, String firstName, String lastName) {
        CompanyInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent invitation token"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BadRequestException("Invitation is no longer active (Status: " + invitation.getStatus() + ")");
        }

        if (invitation.isExpired()) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BadRequestException("Invitation has expired. Please request a new invitation.");
        }

        String email = invitation.getEmail();
        Company company = invitation.getCompany();

        // Load or create user
        boolean isNewUser = false;
        User user = userRepository.findByEmail(email).orElse(null);
        if (user == null) {
            if (password == null || password.isBlank()) {
                throw new BadRequestException("Password is required to create your account");
            }
            String invFullName = invitation.getFullName();
            String fName = (firstName != null && !firstName.isBlank()) ? firstName.trim() :
                    (invFullName != null && !invFullName.isBlank() ? invFullName.split("\\s+")[0] : email.substring(0, email.indexOf('@')));
            String lName = (lastName != null) ? lastName.trim() :
                    (invFullName != null && invFullName.contains(" ") ? invFullName.substring(invFullName.indexOf(" ") + 1).trim() : "");

            Role platformRole = switch (invitation.getRole()) {
                case COMPANY_ADMIN -> Role.COMPANY_ADMIN;
                case RECRUITER -> Role.RECRUITER;
                case HIRING_MANAGER -> Role.HIRING_MANAGER;
                case INTERVIEWER -> Role.INTERVIEWER;
                default -> Role.USER;
            };

            user = User.builder()
                    .email(email)
                    .password(passwordEncoder.encode(password))
                    .firstName(fName)
                    .lastName(lName)
                    .name((fName + " " + lName).trim())
                    .role(platformRole)
                    .active(true)
                    .build();
            user = userRepository.save(user);
            isNewUser = true;
        } else {
            if (user.getRole() == Role.USER) {
                Role platformRole = switch (invitation.getRole()) {
                    case COMPANY_ADMIN -> Role.COMPANY_ADMIN;
                    case RECRUITER -> Role.RECRUITER;
                    case HIRING_MANAGER -> Role.HIRING_MANAGER;
                    case INTERVIEWER -> Role.INTERVIEWER;
                    default -> Role.USER;
                };
                user.setRole(platformRole);
                user = userRepository.save(user);
            }
        }

        // Create membership
        if (!memberRepository.existsByCompanyIdAndUserId(company.getId(), user.getId())) {
            CompanyMember member = CompanyMember.builder()
                    .company(company)
                    .user(user)
                    .role(invitation.getRole())
                    .status(CompanyMemberStatus.ACTIVE)
                    .invitedBy(invitation.getInvitedBy())
                    .department(invitation.getDepartment())
                    .accessType(invitation.getAccessType() != null ? invitation.getAccessType() : "FULL")
                    .permissions(invitation.getPermissions())
                    .joinedAt(LocalDateTime.now())
                    .lastActive(LocalDateTime.now())
                    .build();
            memberRepository.save(member);

            company.setMembersCount((company.getMembersCount() != null ? company.getMembersCount() : 0) + 1);
            companyRepository.save(company);
        }

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        onboardingRepository.findByCompanyId(company.getId()).ifPresent(onboarding -> {
            onboarding.setTeamInvited(true);
            onboardingRepository.save(onboarding);
        });

        auditLogService.logAction(user.getId(), user.getEmail(), company.getId(), company.getEmail(), "INVITATION_ACCEPTED", "Accepted invitation to join " + company.getName() + " as " + invitation.getRole());

        // Dispatch Welcome/Account Created email if new user
        if (isNewUser) {
            try {
                Map<String, Object> welcomeVars = new HashMap<>();
                welcomeVars.put("firstName", user.getFirstName() != null ? user.getFirstName() : user.getEmail());
                welcomeVars.put("companyName", company.getName());
                welcomeVars.put("role", invitation.getRole().getDisplayName());
                welcomeVars.put("activationUrl", "http://localhost:8080/app/onboarding/role-activation.html?token=" + invitation.getToken());
                welcomeVars.put("currentYear", LocalDateTime.now().getYear());

                emailService.sendEmail(SendEmailRequest.builder()
                        .userId(user.getId())
                        .recipientEmail(user.getEmail())
                        .recipientName(user.getName())
                        .emailType(EmailType.INVITED_USER_ACCOUNT_CREATED)
                        .templateVariables(welcomeVars)
                        .idempotencyKey("INVITED_ACCOUNT_CREATED:" + user.getId())
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to dispatch INVITED_USER_ACCOUNT_CREATED email: {}", ex.getMessage());
            }
        }

        // Dispatch INVITATION_ACCEPTED email to inviter
        User inviter = invitation.getInvitedBy();
        if (inviter != null && inviter.getEmail() != null) {
            try {
                Map<String, Object> acceptedVars = new HashMap<>();
                acceptedVars.put("userName", user.getName() != null ? user.getName() : user.getEmail());
                acceptedVars.put("email", user.getEmail());
                acceptedVars.put("companyName", company.getName());
                acceptedVars.put("role", invitation.getRole().getDisplayName());
                acceptedVars.put("department", invitation.getDepartment() != null ? invitation.getDepartment() : "General");
                acceptedVars.put("dashboardUrl", "http://localhost:8080/app/company-owner/organization/team-invitations/team-invitations.html");
                acceptedVars.put("currentYear", LocalDateTime.now().getYear());

                emailService.sendEmail(SendEmailRequest.builder()
                        .userId(inviter.getId())
                        .recipientEmail(inviter.getEmail())
                        .recipientName(inviter.getName())
                        .emailType(EmailType.INVITATION_ACCEPTED)
                        .templateVariables(acceptedVars)
                        .idempotencyKey("INVITATION_ACCEPTED:" + invitation.getId())
                        .build());

                // In-App Notification for Inviter
                notificationService.createNotification(com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                        .userId(inviter.getId())
                        .type(com.hyrrapp.modules.notification.entity.NotificationType.INVITATION_ACCEPTED)
                        .title("Invitation Accepted")
                        .message(user.getName() + " accepted your invitation to join " + company.getName() + " as " + invitation.getRole().getDisplayName() + ".")
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to dispatch INVITATION_ACCEPTED email/notification: {}", ex.getMessage());
            }
        }

        UserPrincipal principal = UserPrincipal.create(user);
        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        String jwtToken = tokenProvider.generateToken(authentication);

        Map<String, Object> result = new HashMap<>();
        result.put("token", jwtToken);
        result.put("user", user.getEmail());
        result.put("companyId", company.getId());
        result.put("companyName", company.getName());
        result.put("role", invitation.getRole().name());
        result.put("message", "Successfully accepted invitation and joined " + company.getName());

        return result;
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> getCompanyInvitations(Long companyId, User currentUser) {
        if (currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.SUPER_ADMIN) {
            Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, currentUser.getId());
            if (memberOpt.isEmpty()) {
                List<CompanyMember> memberships = memberRepository.findByUserId(currentUser.getId());
                if (!memberships.isEmpty()) {
                    companyId = memberships.get(0).getCompany().getId();
                } else {
                    throw new org.springframework.security.access.AccessDeniedException("Access denied: You are not a member of this company");
                }
            }
        }

        return invitationRepository.findByCompanyIdAndStatus(companyId, InvitationStatus.PENDING).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional
    public void revokeInvitation(Long companyId, Long invitationId, User actor) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
            Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, actor.getId());
            CompanyMember member;
            if (memberOpt.isEmpty()) {
                List<CompanyMember> memberships = memberRepository.findByUserId(actor.getId());
                if (!memberships.isEmpty()) {
                    member = memberships.get(0);
                    companyId = member.getCompany().getId();
                } else {
                    throw new org.springframework.security.access.AccessDeniedException("Access denied: You are not a member of this company");
                }
            } else {
                member = memberOpt.get();
            }

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new org.springframework.security.access.AccessDeniedException("Only owners and admins can revoke invitations");
            }
        }

        CompanyInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!invitation.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Invitation does not belong to this company");
        }

        invitation.setStatus(InvitationStatus.REVOKED);
        invitationRepository.save(invitation);

        auditLogService.logAction(actor.getId(), actor.getEmail(), companyId, invitation.getCompany().getEmail(), "INVITATION_REVOKED", "Revoked invitation for " + invitation.getEmail());
        activityLogService.logActivity(companyId, actor, "INVITATION_REVOKED", "Revoked invitation for " + invitation.getEmail(), null, invitation.getEmail(), invitation.getRole().name());

        String finalCompanyName = invitation.getCompany() != null ? invitation.getCompany().getName() : "Organization";
        String finalRecipientName = invitation.getFullName() != null ? invitation.getFullName() : invitation.getEmail();
        String finalRecipientEmail = invitation.getEmail();
        String finalRoleDisplayName = invitation.getRole() != null ? invitation.getRole().getDisplayName() : "TEAM_MEMBER";
        Long finalInvId = invitation.getId();

        // Dispatch INVITATION_REVOKED email to invited recipient
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                Map<String, Object> vars = new HashMap<>();
                vars.put("recipientName", finalRecipientName);
                vars.put("companyName", finalCompanyName);
                vars.put("role", finalRoleDisplayName);
                vars.put("currentYear", LocalDateTime.now().getYear());

                emailService.sendEmail(SendEmailRequest.builder()
                        .recipientEmail(finalRecipientEmail)
                        .recipientName(finalRecipientName)
                        .emailType(EmailType.INVITATION_REVOKED)
                        .templateVariables(vars)
                        .idempotencyKey("INVITATION_REVOKED:" + finalInvId)
                        .build());

                userRepository.findByEmail(finalRecipientEmail).ifPresent(invitedUser -> {
                    notificationService.createNotification(com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                            .userId(invitedUser.getId())
                            .type(com.hyrrapp.modules.notification.entity.NotificationType.INVITATION_REVOKED)
                            .title("Invitation Revoked")
                            .message("Your invitation to join " + finalCompanyName + " has been revoked.")
                            .build());
                });
            } catch (Exception ex) {
                log.warn("Failed to dispatch INVITATION_REVOKED email/notification: {}", ex.getMessage());
            }
        });
    }

    @Transactional
    public InvitationResponse resendInvitation(Long companyId, Long invitationId, User actor) {
        if (actor.getRole() != Role.ADMIN && actor.getRole() != Role.SUPER_ADMIN) {
            Optional<CompanyMember> memberOpt = memberRepository.findByCompanyIdAndUserId(companyId, actor.getId());
            CompanyMember member;
            if (memberOpt.isEmpty()) {
                List<CompanyMember> memberships = memberRepository.findByUserId(actor.getId());
                if (!memberships.isEmpty()) {
                    member = memberships.get(0);
                    companyId = member.getCompany().getId();
                } else {
                    throw new org.springframework.security.access.AccessDeniedException("Access denied: You are not a member of this company");
                }
            } else {
                member = memberOpt.get();
            }

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new org.springframework.security.access.AccessDeniedException("Only owners and admins can resend invitations");
            }
        }

        CompanyInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!invitation.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Invitation does not belong to this company");
        }

        invitation.setToken(UUID.randomUUID().toString());
        invitation.setExpiresAt(LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.PENDING);
        CompanyInvitation saved = invitationRepository.save(invitation);

        activityLogService.logActivity(companyId, actor, "INVITATION_SENT", "Resent invitation email to " + saved.getEmail() + " as " + saved.getRole(), "Expiration extended by 7 days", saved.getEmail(), saved.getRole().name());

        String finalCompanyName = saved.getCompany() != null ? saved.getCompany().getName() : "Organization";
        String finalInviterName = (actor.getName() != null && !actor.getName().isBlank()) ? actor.getName().trim() : actor.getEmail();
        String finalRoleDisplayName = saved.getRole() != null ? saved.getRole().getDisplayName() : "TEAM_MEMBER";
        String finalExpDateStr = saved.getExpiresAt() != null ? saved.getExpiresAt().format(DATE_FORMATTER) : "7 Days";
        String finalDept = saved.getDepartment() != null ? saved.getDepartment() : "General";
        String finalPersonalMsg = saved.getPersonalMessage() != null ? saved.getPersonalMessage() : "";
        String finalEmail = saved.getEmail();
        String finalFullName = saved.getFullName();
        String finalToken = saved.getToken();
        Long finalResendInvId = saved.getId();

        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                dispatchInvitationEmails(finalResendInvId, finalCompanyName, finalInviterName, finalEmail, finalFullName, finalDept, finalRoleDisplayName, finalExpDateStr, finalPersonalMsg, finalToken);
            } catch (Exception ex) {
                log.error("Async email dispatch failed for resent invitation {}: {}", finalResendInvId, ex.getMessage());
            }
        });

        return mapToResponse(saved);
    }

    private void dispatchInvitationEmails(Long invitationId, String companyName, String inviterDisplayName, String email, String fullName, String department, String formattedRole, String expDateFmt, String personalMessage, String token) {
        String recipientName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : email.substring(0, email.indexOf('@'));
        String acceptUrl = "http://localhost:8080/auth/invitation/index.html?token=" + token;

        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("companyName", companyName);
            vars.put("role", formattedRole);
            vars.put("inviterName", inviterDisplayName);
            vars.put("recipientName", recipientName);
            vars.put("invitedEmail", email);
            vars.put("department", department != null ? department : "General");
            vars.put("expirationDate", expDateFmt);
            vars.put("acceptUrl", acceptUrl);
            vars.put("personalMessage", personalMessage != null ? personalMessage : "");
            vars.put("currentYear", LocalDateTime.now().getYear());

            SendEmailRequest req = SendEmailRequest.builder()
                    .recipientEmail(email)
                    .recipientName(recipientName)
                    .subject("You're invited to join " + companyName + " on HirrApp")
                    .emailType(EmailType.COMPANY_INVITATION)
                    .templateVariables(vars)
                    .idempotencyKey("INVITATION_CREATED:" + invitationId + ":" + token)
                    .build();
            com.hyrrapp.modules.email.dto.EmailResponse emailResp = emailService.sendEmail(req);
            if (emailResp != null && emailResp.getStatus() == com.hyrrapp.modules.email.entity.EmailStatus.SENT) {
                try {
                    invitationRepository.findById(invitationId).ifPresent(inv -> {
                        inv.setLastEmailSentAt(LocalDateTime.now());
                        invitationRepository.save(inv);
                    });
                } catch (Exception ex) {
                    log.warn("Failed to update lastEmailSentAt for invitation {}: {}", invitationId, ex.getMessage());
                }
                log.info("COMPANY_INVITATION email successfully sent via SMTP to {}", email);
            } else {
                String errorReason = emailResp != null ? emailResp.getFailureReason() : "Unknown SMTP failure";
                log.warn("SMTP delivery failed for invitation {} to {}: {}. [DEV FALLBACK] Invitation URL: {}", invitationId, email, errorReason, acceptUrl);
            }

            // In-App Notification if user already registered
            userRepository.findByEmail(email).ifPresent(existingUser -> {
                notificationService.createNotification(com.hyrrapp.modules.notification.dto.CreateNotificationCommand.builder()
                        .userId(existingUser.getId())
                        .type(com.hyrrapp.modules.notification.entity.NotificationType.COMPANY_INVITATION)
                        .title("New Company Invitation")
                        .message(inviterDisplayName + " invited you to join " + companyName + " as " + formattedRole + ".")
                        .build());
            });
        } catch (Exception e) {
            log.error("Failed to dispatch COMPANY_INVITATION email to {}: {}", email, e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public InvitationResponse verifyInvitationToken(String token) {
        CompanyInvitation invitation = invitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Invalid or non-existent invitation token"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BadRequestException("Invitation is no longer active (Status: " + invitation.getStatus() + ")");
        }

        if (invitation.isExpired()) {
            throw new BadRequestException("Invitation token has expired");
        }

        return mapToResponse(invitation);
    }

    @Transactional(readOnly = true)
    public List<com.hyrrapp.modules.company.dto.InvitationEmailLogResponse> getInvitationEmailLogs(Long companyId, Long invitationId, User actor) {
        CompanyInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!invitation.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Invitation does not belong to this company");
        }

        List<com.hyrrapp.modules.email.entity.EmailMessage> logs = emailMessageRepository.findByRecipientEmailOrderByCreatedAtDesc(invitation.getEmail());

        return logs.stream().map(msg -> com.hyrrapp.modules.company.dto.InvitationEmailLogResponse.builder()
                .id(msg.getId())
                .emailType(msg.getEmailType())
                .emailTypeFormatted(msg.getEmailType() != null ? msg.getEmailType().name() : "EMAIL")
                .subject(msg.getSubject())
                .recipientEmail(msg.getRecipientEmail())
                .status(msg.getStatus())
                .errorMessage(msg.getFailureReason())
                .retryCount(msg.getAttemptCount())
                .createdAt(msg.getCreatedAt())
                .createdAtFormatted(msg.getCreatedAt() != null ? msg.getCreatedAt().format(DATETIME_FORMATTER) : "N/A")
                .sentAt(msg.getSentAt())
                .sentAtFormatted(msg.getSentAt() != null ? msg.getSentAt().format(DATETIME_FORMATTER) : "Pending")
                .build()
        ).collect(Collectors.toList());
    }

    @Transactional
    public com.hyrrapp.modules.email.dto.EmailResponse retryInvitationEmail(Long companyId, Long invitationId, Long emailId, User actor) {
        CompanyInvitation invitation = invitationRepository.findById(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Invitation not found"));

        if (!invitation.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Invitation does not belong to this company");
        }

        return emailService.retryFailedEmail(emailId, invitation.getEmail());
    }

    private InvitationResponse mapToResponse(CompanyInvitation invitation) {
        List<String> perms = invitation.getPermissions() != null && !invitation.getPermissions().isBlank()
                ? Arrays.stream(invitation.getPermissions().split(",")).map(String::trim).collect(Collectors.toList())
                : List.of("jobs.view", "candidates.view");

        String statusFmt = invitation.getStatus() != null ? invitation.getStatus().name() : "PENDING";
        String expFmt = invitation.getExpiresAt() != null ? invitation.getExpiresAt().format(DATE_FORMATTER) : "N/A";
        String createdFmt = invitation.getCreatedAt() != null ? invitation.getCreatedAt().format(DATE_FORMATTER) : "N/A";

        String invitedByName = "Administrator";
        String invitedByEmail = "admin@hirrapp.com";
        if (invitation.getInvitedBy() != null) {
            User u = invitation.getInvitedBy();
            if (u.getName() != null && !u.getName().isBlank()) {
                invitedByName = u.getName();
            } else if (u.getFirstName() != null && !u.getFirstName().isBlank()) {
                invitedByName = (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim();
            } else if (u.getEmail() != null) {
                invitedByName = u.getEmail();
            }
            if (u.getEmail() != null) {
                invitedByEmail = u.getEmail();
            }
        }

        Long compId = invitation.getCompany() != null ? invitation.getCompany().getId() : null;
        String compName = (invitation.getCompany() != null && invitation.getCompany().getName() != null) ? invitation.getCompany().getName() : "Organization";

        LocalDateTime lastEmailSent = invitation.getLastEmailSentAt() != null ? invitation.getLastEmailSentAt() : invitation.getCreatedAt();
        String lastEmailSentFmt = lastEmailSent != null ? lastEmailSent.format(DATETIME_FORMATTER) : createdFmt;

        return InvitationResponse.builder()
                .id(invitation.getId())
                .companyId(compId)
                .companyName(compName)
                .email(invitation.getEmail())
                .fullName(invitation.getFullName())
                .department(invitation.getDepartment() != null ? invitation.getDepartment() : "General")
                .role(invitation.getRole())
                .accessType(invitation.getAccessType() != null ? invitation.getAccessType() : "FULL")
                .permissions(perms)
                .personalMessage(invitation.getPersonalMessage())
                .token(invitation.getToken())
                .status(invitation.getStatus())
                .statusFormatted(statusFmt)
                .invitedByName(invitedByName)
                .invitedByEmail(invitedByEmail)
                .expiresAt(invitation.getExpiresAt())
                .expiresAtFormatted(expFmt)
                .lastEmailSentAt(lastEmailSent)
                .lastEmailSentAtFormatted(lastEmailSentFmt)
                .lastEmailStatus("Sent")
                .createdAt(invitation.getCreatedAt())
                .createdAtFormatted(createdFmt)
                .build();
    }
}
