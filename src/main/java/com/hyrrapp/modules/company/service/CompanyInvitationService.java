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
    private final SuperAdminAuditLogService auditLogService;
    private final CompanyActivityLogService activityLogService;

    private static final java.time.format.DateTimeFormatter DATE_FORMATTER = java.time.format.DateTimeFormatter.ofPattern("MMM dd, yyyy");

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, User inviter) {
        return createInvitation(companyId, email, role, null, null, "FULL", null, null, inviter);
    }

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, String fullName, String department, String accessType, List<String> permissions, User inviter) {
        return createInvitation(companyId, email, role, fullName, department, accessType, permissions, null, inviter);
    }

    @Transactional
    public InvitationResponse createInvitation(Long companyId, String email, CompanyRole role, String fullName, String department, String accessType, List<String> permissions, String personalMessage, User inviter) {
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

        // 4. Create Invitation Token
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
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        CompanyInvitation saved = invitationRepository.save(invitation);

        auditLogService.logAction(inviter.getId(), inviter.getEmail(), companyId, company.getEmail(), "INVITATION_CREATED", "Invited " + normalizedEmail + " as " + role + " to company " + company.getName());
        activityLogService.logActivity(companyId, inviter, "INVITATION_SENT", "Invitation sent to " + normalizedEmail + " as " + role, "Access: " + normAccessType, normalizedEmail, role.name());

        // Dispatch 4 Types of SMTP Emails asynchronously in background so REST API responds instantly (< 100ms)
        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                dispatchInvitationEmails(company, saved, inviter, normalizedEmail, formattedName, department, normAccessType, normPermissions, token);
            } catch (Exception ex) {
                log.error("Async email dispatch failed for invitation {}: {}", saved.getId(), ex.getMessage());
            }
        });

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

            // Set role matching company role or USER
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
        } else {
            // Update user role if user role is default USER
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

            // Increment company member count
            company.setMembersCount((company.getMembersCount() != null ? company.getMembersCount() : 0) + 1);
            companyRepository.save(company);
        }

        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitationRepository.save(invitation);

        // Update onboarding status
        onboardingRepository.findByCompanyId(company.getId()).ifPresent(onboarding -> {
            onboarding.setTeamInvited(true);
            onboardingRepository.save(onboarding);
        });

        auditLogService.logAction(user.getId(), user.getEmail(), company.getId(), company.getEmail(), "INVITATION_ACCEPTED", "Accepted invitation to join " + company.getName() + " as " + invitation.getRole());

        // Generate authentication token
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
        // Multi-tenant check with Platform ADMIN / SUPER_ADMIN bypass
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

        return invitationRepository.findByCompanyId(companyId).stream()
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

        // Reset expiration timer & refresh token
        invitation.setToken(UUID.randomUUID().toString());
        invitation.setExpiresAt(LocalDateTime.now().plusDays(7));
        invitation.setStatus(InvitationStatus.PENDING);
        CompanyInvitation saved = invitationRepository.save(invitation);

        activityLogService.logActivity(companyId, actor, "INVITATION_SENT", "Resent invitation email to " + saved.getEmail() + " as " + saved.getRole(), "Expiration extended by 7 days", saved.getEmail(), saved.getRole().name());

        List<String> permsList = saved.getPermissions() != null && !saved.getPermissions().isBlank()
                ? Arrays.stream(saved.getPermissions().split(",")).map(String::trim).collect(Collectors.toList())
                : List.of();

        java.util.concurrent.CompletableFuture.runAsync(() -> {
            try {
                dispatchInvitationEmails(saved.getCompany(), saved, actor, saved.getEmail(), saved.getFullName(), saved.getDepartment(), saved.getAccessType(), permsList, saved.getToken());
            } catch (Exception ex) {
                log.error("Async email dispatch failed for resent invitation {}: {}", saved.getId(), ex.getMessage());
            }
        });

        return mapToResponse(saved);
    }

    private void dispatchInvitationEmails(Company company, CompanyInvitation invitation, User inviter, String email, String fullName, String department, String accessType, List<String> permissions, String token) {
        String recipientName = (fullName != null && !fullName.isBlank()) ? fullName.trim() : email.substring(0, email.indexOf('@'));
        String inviterDisplayName = (inviter != null && inviter.getName() != null && !inviter.getName().isBlank()) ? inviter.getName().trim() : (inviter != null ? inviter.getEmail() : "Administrator");
        String acceptUrl = "http://localhost:8080/auth/register/?inviteToken=" + token;
        String loginUrl = "http://localhost:8080/auth/login/";
        String formattedRole = invitation.getRole() != null ? invitation.getRole().name() : "TEAM_MEMBER";
        String accessMode = (accessType != null && !accessType.isBlank()) ? accessType : "FULL";
        String permSummary = permissions != null && !permissions.isEmpty() ? String.join(", ", permissions) : "Standard Role Permissions";
        String tempPasscode = token.length() >= 8 ? token.substring(0, 8).toUpperCase() : "INVITE2026";

        // 1. Welcome & Team Invitation Email (SMTP)
        try {
            Map<String, Object> vars1 = new HashMap<>();
            vars1.put("companyName", company.getName());
            vars1.put("role", formattedRole);
            vars1.put("inviterName", inviterDisplayName);
            vars1.put("inviteToken", token);
            vars1.put("acceptUrl", acceptUrl);
            vars1.put("department", department != null ? department : "General");

            SendEmailRequest req1 = SendEmailRequest.builder()
                    .recipientEmail(email)
                    .recipientName(recipientName)
                    .subject("Welcome to " + company.getName() + " Team on HirrApp — Official Invitation")
                    .emailType(EmailType.COMPANY_TEAM_INVITATION)
                    .templateVariables(vars1)
                    .build();
            emailService.sendEmail(req1);
        } catch (Exception e) {
            log.warn("Failed to dispatch Email 1 (Welcome & Invitation) to {}: {}", email, e.getMessage(), e);
        }

        // 2. Account Status & Role Access Scope Notice Email (SMTP)
        try {
            Map<String, Object> vars2 = new HashMap<>();
            vars2.put("name", recipientName);
            vars2.put("subject", "Account Status Notice: " + formattedRole + " Access Configured for " + company.getName());
            String htmlMsg2 = "<p style=\"margin-top: 0; margin-bottom: 20px; font-size: 14px; color: #475569; line-height: 1.6;\">Your account status for <strong style=\"color: #0f172a;\">" + company.getName() + "</strong> has been configured.</p>"
                    + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 20px 24px; margin: 20px 0 24px 0;\">"
                    + "<div style=\"font-size: 12px; font-weight: 800; color: #0f172a; text-transform: uppercase; letter-spacing: 0.06em; margin-bottom: 12px; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px;\">Role & Access Summary</div>"
                    + "<table style=\"width: 100%; border-collapse: collapse; font-size: 13.5px;\">"
                    + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 35%;\">Organization:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + company.getName() + "</td></tr>"
                    + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">Configured Role:</td><td style=\"padding: 6px 0;\"><span style=\"background: #eff6ff; color: #2563eb; font-weight: 700; font-size: 11.5px; padding: 4px 10px; border-radius: 6px; border: 1px solid #bfdbfe; display: inline-block;\">" + formattedRole + "</span></td></tr>"
                    + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">Access Mode:</td><td style=\"padding: 6px 0;\"><span style=\"background: #ecfdf5; color: #059669; font-weight: 700; font-size: 11.5px; padding: 4px 10px; border-radius: 6px; border: 1px solid #a7f3d0; display: inline-block;\">" + accessMode + " Access</span></td></tr>"
                    + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; vertical-align: top;\">Permissions:</td><td style=\"padding: 6px 0; color: #334155; font-size: 13px; line-height: 1.5;\">" + permSummary + "</td></tr>"
                    + "</table></div>"
                    + "<div style=\"text-align: center; margin: 28px 0;\"><a href=\"" + acceptUrl + "\" style=\"background: linear-gradient(135deg, #2563eb 0%, #4f46e5 100%); color: #ffffff; padding: 13px 28px; border-radius: 8px; text-decoration: none; font-weight: 700; font-size: 14px; display: inline-block; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35);\">Accept Invitation & Activate Account &rarr;</a></div>";
            vars2.put("htmlMessage", htmlMsg2);

            SendEmailRequest req2 = SendEmailRequest.builder()
                    .recipientEmail(email)
                    .recipientName(recipientName)
                    .subject("Account Status Notice: " + formattedRole + " Access Configured for " + company.getName())
                    .emailType(EmailType.GENERAL)
                    .templateVariables(vars2)
                    .build();
            emailService.sendEmail(req2);
        } catch (Exception e) {
            log.warn("Failed to dispatch Email 2 (Account Status Notice) to {}: {}", email, e.getMessage(), e);
        }

        // 3. Default Credentials & Initial Setup Instructions Email (SMTP)
        try {
            Map<String, Object> vars3 = new HashMap<>();
            vars3.put("name", recipientName);
            vars3.put("subject", "Your Initial Account Access & Credentials for HirrApp");
            String htmlMsg3 = "<p style=\"margin-top: 0; margin-bottom: 20px; font-size: 14px; color: #475569; line-height: 1.6;\">Your initial account access has been setup for <strong style=\"color: #0f172a;\">" + company.getName() + "</strong> on HirrApp. Please find your login credentials below:</p>"
                    + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 20px 24px; margin: 20px 0 24px 0;\">"
                    + "<div style=\"font-size: 12px; font-weight: 800; color: #0f172a; text-transform: uppercase; letter-spacing: 0.06em; margin-bottom: 14px; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px;\">Account Credentials Summary</div>"
                    + "<table style=\"width: 100%; border-collapse: collapse; font-size: 13.5px;\">"
                    + "<tr><td style=\"padding: 8px 0; color: #64748b; font-weight: 600; width: 40%;\">Account Email:</td><td style=\"padding: 8px 0; font-weight: 700; color: #0f172a;\">" + email + "</td></tr>"
                    + "<tr><td style=\"padding: 8px 0; color: #64748b; font-weight: 600;\">Temporary Passcode:</td><td style=\"padding: 8px 0;\"><span style=\"background: #f1f5f9; border: 1px dashed #cbd5e1; color: #0f172a; font-family: monospace; font-weight: 800; font-size: 15px; padding: 6px 14px; border-radius: 8px; letter-spacing: 0.08em; display: inline-block;\">" + tempPasscode + "</span></td></tr>"
                    + "<tr><td style=\"padding: 8px 0; color: #64748b; font-weight: 600;\">Access Scope:</td><td style=\"padding: 8px 0; font-weight: 600; color: #2563eb;\">" + formattedRole + "</td></tr>"
                    + "</table></div>"
                    + "<div style=\"text-align: center; margin: 28px 0;\"><a href=\"" + acceptUrl + "\" style=\"background: linear-gradient(135deg, #2563eb 0%, #4f46e5 100%); color: #ffffff; padding: 13px 28px; border-radius: 8px; text-decoration: none; font-weight: 700; font-size: 14px; display: inline-block; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35);\">Activate Account & Set Password &rarr;</a></div>"
                    + "<p style=\"font-size: 12.5px; color: #64748b; margin-top: 16px; margin-bottom: 0;\">Note: For security reasons, please activate your account and change your temporary password immediately upon your first sign in.</p>";
            vars3.put("htmlMessage", htmlMsg3);

            SendEmailRequest req3 = SendEmailRequest.builder()
                    .recipientEmail(email)
                    .recipientName(recipientName)
                    .subject("Your Initial Account Access & Credentials for HirrApp")
                    .emailType(EmailType.GENERAL)
                    .templateVariables(vars3)
                    .build();
            emailService.sendEmail(req3);
        } catch (Exception e) {
            log.warn("Failed to dispatch Email 3 (Default Credentials) to {}: {}", email, e.getMessage(), e);
        }

        // 4. Team Onboarding & Workspace Quick Start Guide Email (SMTP)
        try {
            Map<String, Object> vars4 = new HashMap<>();
            vars4.put("name", recipientName);
            vars4.put("subject", "Getting Started Guide: Onboarding & Team Workspace Instructions for " + company.getName());
            String htmlMsg4 = "<p style=\"margin-top: 0; margin-bottom: 20px; font-size: 14px; color: #475569; line-height: 1.6;\">Welcome to <strong style=\"color: #0f172a;\">" + company.getName() + "</strong> on HirrApp! Here are 3 quick steps to get started:</p>"
                    + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 20px 24px; margin: 20px 0 24px 0;\">"
                    + "<div style=\"font-size: 12px; font-weight: 800; color: #0f172a; text-transform: uppercase; letter-spacing: 0.06em; margin-bottom: 14px; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px;\">3-Step Quick Start Guide</div>"
                    + "<div style=\"margin-bottom: 14px;\"><div style=\"font-weight: 700; color: #0f172a; font-size: 13.5px; margin-bottom: 2px;\">1. Activate Your Invitation Link</div><div style=\"font-size: 13px; color: #475569;\">Click the button below to activate your team membership.</div></div>"
                    + "<div style=\"margin-bottom: 14px;\"><div style=\"font-weight: 700; color: #0f172a; font-size: 13.5px; margin-bottom: 2px;\">2. Set Password & Profile</div><div style=\"font-size: 13px; color: #475569;\">Set your secure password and complete your member profile details.</div></div>"
                    + "<div><div style=\"font-weight: 700; color: #0f172a; font-size: 13.5px; margin-bottom: 2px;\">3. Access Role Workspace</div><div style=\"font-size: 13px; color: #475569;\">Access your <strong style=\"color: #2563eb;\">" + formattedRole + "</strong> workspace to publish jobs, review candidate applications, and collaborate with your hiring team.</div></div>"
                    + "</div>"
                    + "<div style=\"text-align: center; margin: 28px 0;\"><a href=\"" + acceptUrl + "\" style=\"background: linear-gradient(135deg, #2563eb 0%, #4f46e5 100%); color: #ffffff; padding: 13px 28px; border-radius: 8px; text-decoration: none; font-weight: 700; font-size: 14px; display: inline-block; box-shadow: 0 4px 14px rgba(37, 99, 235, 0.35);\">Start Onboarding & Join Team &rarr;</a></div>"
                    + "<p style=\"font-size: 13px; color: #64748b; margin-top: 16px; margin-bottom: 0;\">Need assistance? Contact your administrator <strong style=\"color: #0f172a;\">" + inviterDisplayName + "</strong>.</p>";
            vars4.put("htmlMessage", htmlMsg4);

            SendEmailRequest req4 = SendEmailRequest.builder()
                    .recipientEmail(email)
                    .recipientName(recipientName)
                    .subject("Getting Started Guide: Onboarding & Team Workspace Instructions for " + company.getName())
                    .emailType(EmailType.GENERAL)
                    .templateVariables(vars4)
                    .build();
            emailService.sendEmail(req4);
        } catch (Exception e) {
            log.warn("Failed to dispatch Email 4 (Onboarding Guide) to {}: {}", email, e.getMessage(), e);
        }

        // 5. Inviter Confirmation / Audit Receipt Email (SMTP)
        if (inviter != null && inviter.getEmail() != null) {
            try {
                Map<String, Object> vars5 = new HashMap<>();
                vars5.put("name", inviterDisplayName);
                vars5.put("subject", "[Audit Receipt] Team Member Invitation Dispatched to " + email);
                String htmlMsg5 = "<p style=\"margin-top: 0; margin-bottom: 20px; font-size: 14px; color: #475569; line-height: 1.6;\">The team invitation suite was successfully dispatched to <strong style=\"color: #0f172a;\">" + recipientName + "</strong> (<a href=\"mailto:" + email + "\" style=\"color: #2563eb; text-decoration: none;\">" + email + "</a>).</p>"
                        + "<div style=\"background-color: #f8fafc; border: 1px solid #e2e8f0; border-radius: 12px; padding: 20px 24px; margin: 20px 0 24px 0;\">"
                        + "<div style=\"font-size: 12px; font-weight: 800; color: #0f172a; text-transform: uppercase; letter-spacing: 0.06em; margin-bottom: 12px; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px;\">Dispatch Details</div>"
                        + "<table style=\"width: 100%; border-collapse: collapse; font-size: 13.5px;\">"
                        + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600; width: 40%;\">Recipient Name:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + recipientName + "</td></tr>"
                        + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">Recipient Email:</td><td style=\"padding: 6px 0; font-weight: 600; color: #2563eb;\">" + email + "</td></tr>"
                        + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">Assigned Role:</td><td style=\"padding: 6px 0;\"><span style=\"background: #eff6ff; color: #2563eb; font-weight: 700; font-size: 11.5px; padding: 4px 10px; border-radius: 6px; border: 1px solid #bfdbfe; display: inline-block;\">" + formattedRole + "</span></td></tr>"
                        + "<tr><td style=\"padding: 6px 0; color: #64748b; font-weight: 600;\">Organization:</td><td style=\"padding: 6px 0; font-weight: 700; color: #0f172a;\">" + company.getName() + "</td></tr>"
                        + "</table></div>";
                vars5.put("htmlMessage", htmlMsg5);

                SendEmailRequest req5 = SendEmailRequest.builder()
                        .recipientEmail(inviter.getEmail())
                        .recipientName(inviterDisplayName)
                        .subject("[Audit Receipt] Team Member Invitation Dispatched to " + email)
                        .emailType(EmailType.GENERAL)
                        .templateVariables(vars5)
                        .build();
                emailService.sendEmail(req5);
            } catch (Exception e) {
                log.warn("Failed to dispatch Email 5 (Inviter Audit Receipt) to {}: {}", inviter.getEmail(), e.getMessage(), e);
            }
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
                .token(invitation.getToken())
                .status(invitation.getStatus())
                .statusFormatted(statusFmt)
                .invitedByName(invitedByName)
                .invitedByEmail(invitedByEmail)
                .expiresAt(invitation.getExpiresAt())
                .expiresAtFormatted(expFmt)
                .createdAt(invitation.getCreatedAt())
                .createdAtFormatted(createdFmt)
                .build();
    }
}
