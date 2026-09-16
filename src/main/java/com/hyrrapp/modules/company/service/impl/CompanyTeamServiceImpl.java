package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyInvitationRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.CompanyTeamService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyTeamServiceImpl implements CompanyTeamService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyInvitationRepository companyInvitationRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;
    private final JobPostingRepository jobPostingRepository;
    private final PasswordEncoder passwordEncoder;
    private final CompanyActivityLogService activityLogService;
    private final com.hyrrapp.modules.email.service.EmailCommunicationService emailService;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter DATETIME_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    @Override
    @Transactional
    public List<TeamMemberResponse> getTeamMembers(Long companyId, User currentUser) {
        return getTeamMembers(companyId, null, null, null, null, currentUser);
    }

    @Override
    @Transactional
    public List<TeamMemberResponse> getTeamMembers(Long companyId, String search, CompanyRole role, String department, CompanyMemberStatus status, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);
        ensureCompanyMembersSeeded(companyId, currentUser);
        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);

        return members.stream()
                .filter(m -> {
                    // By default filter out soft-deleted members unless specifically requesting REMOVED or DELETED status
                    if (status != null) {
                        if (status == CompanyMemberStatus.PENDING) {
                            if (m.getStatus() != CompanyMemberStatus.INVITED && m.getStatus() != CompanyMemberStatus.PENDING) return false;
                        } else if (m.getStatus() != status) {
                            return false;
                        }
                    } else {
                        if (m.getStatus() == CompanyMemberStatus.REMOVED || m.getStatus() == CompanyMemberStatus.DELETED) {
                            return false;
                        }
                    }

                    if (role != null && m.getRole() != role) {
                        return false;
                    }
                    if (department != null && !department.isBlank() && !"ALL".equalsIgnoreCase(department)) {
                        if (m.getDepartment() == null || !m.getDepartment().equalsIgnoreCase(department.trim())) {
                            return false;
                        }
                    }
                    if (search != null && !search.isBlank()) {
                        String q = search.trim().toLowerCase();
                        boolean nameMatch = m.getUser() != null && m.getUser().getName() != null && m.getUser().getName().toLowerCase().contains(q);
                        boolean emailMatch = m.getUser() != null && m.getUser().getEmail() != null && m.getUser().getEmail().toLowerCase().contains(q);
                        boolean deptMatch = m.getDepartment() != null && m.getDepartment().toLowerCase().contains(q);
                        boolean titleMatch = m.getTitle() != null && m.getTitle().toLowerCase().contains(q);
                        return nameMatch || emailMatch || deptMatch || titleMatch;
                    }
                    return true;
                })
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamMemberResponse> getDeletedMembers(Long companyId, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);
        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);

        return members.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.REMOVED || m.getStatus() == CompanyMemberStatus.DELETED)
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TeamMemberDetailResponse getTeamMemberDetail(Long companyId, Long memberId, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);

        CompanyMember member = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!member.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        return mapToDetailResponse(member);
    }

    @Override
    @Transactional
    public TeamSectionStatsResponse getTeamStats(Long companyId, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);
        ensureCompanyMembersSeeded(companyId, currentUser);

        List<CompanyMember> members = companyMemberRepository.findByCompanyId(companyId);
        List<CompanyMember> activeMembers = members.stream()
                .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                .collect(Collectors.toList());

        long activeCount = activeMembers.stream().filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE).count();
        long deletedCount = members.stream().filter(m -> m.getStatus() == CompanyMemberStatus.REMOVED || m.getStatus() == CompanyMemberStatus.DELETED).count();
        long pendingInvitations = companyInvitationRepository.countByCompanyIdAndStatus(companyId, InvitationStatus.PENDING);

        Set<CompanyRole> configuredRoles = activeMembers.stream().map(CompanyMember::getRole).collect(Collectors.toSet());

        Map<String, Long> deptBreakdown = activeMembers.stream()
                .collect(Collectors.groupingBy(
                        m -> m.getDepartment() != null && !m.getDepartment().isBlank() ? m.getDepartment() : "General",
                        Collectors.counting()
                ));

        Map<String, Long> roleBreakdown = activeMembers.stream()
                .collect(Collectors.groupingBy(
                        m -> m.getRole().name(),
                        Collectors.counting()
                ));

        return TeamSectionStatsResponse.builder()
                .totalMembersCount((long) activeMembers.size())
                .activeMembersCount(activeCount)
                .pendingInvitationsCount(pendingInvitations)
                .rolesConfiguredCount((long) configuredRoles.size())
                .deletedMembersCount(deletedCount)
                .departmentBreakdown(deptBreakdown)
                .roleBreakdown(roleBreakdown)
                .build();
    }

    @Override
    @Transactional
    public TeamMemberResponse inviteMember(Long companyId, InviteMemberRequest request, User currentUser) {
        CompanyMember actorMember = verifyCompanyManagementAccess(companyId, currentUser);

        if (request.getRole() == CompanyRole.COMPANY_OWNER) {
            if (currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.SUPER_ADMIN &&
                (actorMember == null || actorMember.getRole() != CompanyRole.COMPANY_OWNER)) {
                throw new AccessDeniedException("Only a COMPANY_OWNER can invite or assign another COMPANY_OWNER");
            }
        }

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        String email = request.getEmail().trim().toLowerCase();
        String firstName = request.getFirstName();
        String lastName = request.getLastName();
        if ((firstName == null || firstName.isBlank()) && request.getFullName() != null && !request.getFullName().isBlank()) {
            String[] parts = request.getFullName().trim().split("\\s+", 2);
            firstName = parts[0];
            lastName = parts.length > 1 ? parts[1] : "";
        }
        if (firstName == null || firstName.isBlank()) {
            firstName = email.substring(0, email.indexOf('@'));
        }
        if (lastName == null) {
            lastName = "";
        }

        final String finalFirstName = firstName;
        final String finalLastName = lastName;

        User targetUser = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = User.builder()
                    .email(email)
                    .firstName(finalFirstName)
                    .lastName(finalLastName)
                    .name((finalFirstName + " " + finalLastName).trim())
                    .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .role(mapCompanyRoleToPlatformRole(request.getRole()))
                    .active(true)
                    .build();
            return userRepository.save(newUser);
        });

        if (companyMemberRepository.existsByUserIdAndCompanyId(targetUser.getId(), companyId)) {
            CompanyMember existing = companyMemberRepository.findByUserIdAndCompanyId(targetUser.getId(), companyId).orElse(null);
            if (existing != null && (existing.getStatus() == CompanyMemberStatus.REMOVED || existing.getStatus() == CompanyMemberStatus.DELETED)) {
                // Re-activate member if previously soft deleted
                existing.setStatus(CompanyMemberStatus.ACTIVE);
                existing.setRole(request.getRole());
                existing.setDepartment(request.getDepartment());
                existing.setRemovedAt(null);
                existing.setRemovedBy(null);
                existing.setJoinedAt(LocalDateTime.now());
                CompanyMember saved = companyMemberRepository.save(existing);
                return mapToResponse(saved);
            }
            throw new DuplicateResourceException("User is already an active member of this company");
        }

        String permsStr = request.getPermissions() != null ? String.join(",", request.getPermissions()) : null;

        CompanyMember newMember = CompanyMember.builder()
                .company(company)
                .user(targetUser)
                .role(request.getRole())
                .status(CompanyMemberStatus.ACTIVE)
                .invitedBy(currentUser)
                .department(request.getDepartment())
                .phone(request.getPhone())
                .location(request.getLocation())
                .accessType(request.getAccessType() != null ? request.getAccessType() : "FULL")
                .permissions(permsStr)
                .joinedAt(LocalDateTime.now())
                .lastActive(LocalDateTime.now())
                .build();

        CompanyMember saved = companyMemberRepository.save(newMember);

        company.setMembersCount((int) companyMemberRepository.countByCompanyId(companyId));
        companyRepository.save(company);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public TeamMemberResponse updateMemberRole(Long companyId, Long memberId, UpdateMemberRoleRequest request, User currentUser) {
        CompanyMember actorMember = verifyCompanyManagementAccess(companyId, currentUser);

        CompanyMember targetMember = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!targetMember.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        if (targetMember.getRole() == CompanyRole.COMPANY_OWNER) {
            if (currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.SUPER_ADMIN &&
                (actorMember == null || actorMember.getRole() != CompanyRole.COMPANY_OWNER)) {
                throw new AccessDeniedException("Only a COMPANY_OWNER can modify a COMPANY_OWNER role");
            }
        }

        if (request.getRole() == CompanyRole.COMPANY_OWNER) {
            if (currentUser.getRole() != Role.ADMIN && currentUser.getRole() != Role.SUPER_ADMIN &&
                (actorMember == null || actorMember.getRole() != CompanyRole.COMPANY_OWNER)) {
                throw new AccessDeniedException("Only a COMPANY_OWNER can assign COMPANY_OWNER role");
            }
        }

        targetMember.setRole(request.getRole());
        if (request.getStatus() != null) {
            targetMember.setStatus(request.getStatus());
        }
        if (request.getDepartment() != null) {
            targetMember.setDepartment(request.getDepartment());
        }
        if (request.getTitle() != null) {
            targetMember.setTitle(request.getTitle());
        }
        if (request.getPhone() != null) {
            targetMember.setPhone(request.getPhone());
        }
        if (request.getLocation() != null) {
            targetMember.setLocation(request.getLocation());
        }
        if (request.getTimeZone() != null) {
            targetMember.setTimeZone(request.getTimeZone());
        }
        if (request.getAbout() != null) {
            targetMember.setAbout(request.getAbout());
        }
        if (request.getAccessType() != null) {
            targetMember.setAccessType(request.getAccessType());
        }
        if (request.getPermissions() != null) {
            targetMember.setPermissions(String.join(",", request.getPermissions()));
        }

        User user = targetMember.getUser();
        if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            user.setRole(mapCompanyRoleToPlatformRole(request.getRole()));
            userRepository.save(user);
        }

        CompanyMember updated = companyMemberRepository.save(targetMember);

        String memberName = updated.getUser() != null && updated.getUser().getName() != null ? updated.getUser().getName() : "Team Member";
        activityLogService.logActivity(companyId, currentUser, "ROLE_CHANGED", "Role updated to " + updated.getRole() + " for " + memberName, "Department: " + updated.getDepartment(), updated.getUser() != null ? updated.getUser().getEmail() : null, updated.getRole().name());

        return mapToResponse(updated);
    }

    @Override
    @Transactional
    public void removeMember(Long companyId, Long memberId, User currentUser) {
        CompanyMember actorMember = verifyCompanyManagementAccess(companyId, currentUser);

        CompanyMember targetMember = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!targetMember.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        if (targetMember.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new AccessDeniedException("COMPANY_OWNER cannot be deleted or removed from the team. Use Ownership Transfer instead.");
        }

        // Soft Delete: Move member to Deleted Pool instead of hard-deleting from DB
        targetMember.setStatus(CompanyMemberStatus.REMOVED);
        targetMember.setRemovedAt(LocalDateTime.now());
        targetMember.setRemovedBy(currentUser);
        companyMemberRepository.save(targetMember);

        Company company = companyRepository.findById(companyId).orElse(null);
        if (company != null) {
            long activeCount = companyMemberRepository.findByCompanyId(companyId).stream()
                    .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                    .count();
            company.setMembersCount((int) activeCount);
            companyRepository.save(company);
        }

        String targetName = targetMember.getUser() != null && targetMember.getUser().getName() != null ? targetMember.getUser().getName() : "Team Member";
        activityLogService.logActivity(companyId, currentUser, "MEMBER_REMOVED", "Moved " + targetName + " to deleted pool", "Original Role: " + targetMember.getRole(), targetMember.getUser() != null ? targetMember.getUser().getEmail() : null, targetMember.getRole().name());
    }

    @Override
    @Transactional
    public TeamMemberResponse restoreMember(Long companyId, Long memberId, User currentUser) {
        verifyCompanyManagementAccess(companyId, currentUser);

        CompanyMember targetMember = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!targetMember.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        targetMember.setStatus(CompanyMemberStatus.ACTIVE);
        targetMember.setRemovedAt(null);
        targetMember.setRemovedBy(null);

        CompanyMember restored = companyMemberRepository.save(targetMember);

        Company company = companyRepository.findById(companyId).orElse(null);
        if (company != null) {
            long activeCount = companyMemberRepository.findByCompanyId(companyId).stream()
                    .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                    .count();
            company.setMembersCount((int) activeCount);
            companyRepository.save(company);
        }

        String restoredName = restored.getUser() != null && restored.getUser().getName() != null ? restored.getUser().getName() : "Team Member";
        activityLogService.logActivity(companyId, currentUser, "MEMBER_RESTORED", "Restored " + restoredName + " to active team status", "Role: " + restored.getRole(), restored.getUser() != null ? restored.getUser().getEmail() : null, restored.getRole().name());

        return mapToResponse(restored);
    }

    @Override
    @Transactional
    public void permanentlyDeleteMember(Long companyId, Long memberId, User currentUser) {
        CompanyMember actorMember = verifyCompanyManagementAccess(companyId, currentUser);

        CompanyMember targetMember = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!targetMember.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        if (targetMember.getRole() == CompanyRole.COMPANY_OWNER) {
            throw new AccessDeniedException("Only non-owner members can be purged");
        }

        companyMemberRepository.delete(targetMember);

        Company company = companyRepository.findById(companyId).orElse(null);
        if (company != null) {
            long activeCount = companyMemberRepository.findByCompanyId(companyId).stream()
                    .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                    .count();
            company.setMembersCount((int) activeCount);
            companyRepository.save(company);
        }
    }

    @Override
    @Transactional
    public void sendMemberMessage(Long companyId, Long memberId, SendMemberMessageRequest request, User currentUser) {
        verifyCompanyManagementAccess(companyId, currentUser);

        CompanyMember targetMember = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found with id: " + memberId));

        if (!targetMember.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        String recipientEmail = targetMember.getUser() != null ? targetMember.getUser().getEmail() : null;
        if (recipientEmail == null || recipientEmail.isBlank()) {
            throw new BadRequestException("Target member has no registered email address");
        }

        try {
            Map<String, Object> vars = new HashMap<>();
            vars.put("senderName", currentUser.getName());
            vars.put("companyName", targetMember.getCompany().getName());
            vars.put("messageSubject", request.getSubject());
            vars.put("messageContent", request.getMessage());

            com.hyrrapp.modules.email.dto.SendEmailRequest emailReq = com.hyrrapp.modules.email.dto.SendEmailRequest.builder()
                    .recipientEmail(recipientEmail)
                    .recipientName(targetMember.getUser().getName())
                    .subject("[" + targetMember.getCompany().getName() + "] Message: " + request.getSubject())
                    .emailType(com.hyrrapp.modules.email.entity.EmailType.COMPANY_TEAM_INVITATION)
                    .templateVariables(vars)
                    .build();
            emailService.sendEmail(emailReq);
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(CompanyTeamServiceImpl.class).warn("Failed to dispatch team message to {}: {}", recipientEmail, e.getMessage());
        }

        activityLogService.logActivity(companyId, currentUser, "MESSAGE_SENT", "Sent direct message to " + recipientEmail + ": " + request.getSubject(), null, recipientEmail, targetMember.getRole().name());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getCompanyDashboardStats(Long companyId, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);
        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        long teamMembersCount = companyMemberRepository.findByCompanyId(companyId).stream()
                .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                .count();
        long activeJobsCount = company.getJobsCount() != null ? company.getJobsCount() : 0;
        long applicationsCount = jobApplicationRepository.countByCompanyNameIgnoreCase(company.getName());
        long interviewsCount = interviewRepository.count();

        Map<String, Long> statusCountsMap = new HashMap<>();
        statusCountsMap.put("newCount", jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(company.getName(), com.hyrrapp.modules.application.entity.ApplicationStatus.APPLIED));
        statusCountsMap.put("reviewCount", jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(company.getName(), com.hyrrapp.modules.application.entity.ApplicationStatus.SCREENING));
        statusCountsMap.put("interviewCount", jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(company.getName(), com.hyrrapp.modules.application.entity.ApplicationStatus.INTERVIEW));
        statusCountsMap.put("shortlistCount", jobApplicationRepository.countByCompanyNameIgnoreCaseAndStatus(company.getName(), com.hyrrapp.modules.application.entity.ApplicationStatus.OFFER));
        statusCountsMap.put("hiredCount", 0L);

        Map<String, Object> stats = new HashMap<>();
        stats.put("companyId", company.getId());
        stats.put("companyName", company.getName());
        stats.put("activeJobs", activeJobsCount);
        stats.put("applicationsCount", applicationsCount);
        stats.put("totalApplications", applicationsCount);
        stats.put("interviewsCount", interviewsCount);
        stats.put("scheduledInterviews", interviewsCount);
        stats.put("teamMembersCount", teamMembersCount);
        stats.put("teamMembers", teamMembersCount);
        stats.put("statusCounts", statusCountsMap);

        return stats;
    }

    private void verifyCompanyAccess(Long companyId, User currentUser) {
        ensureCompanyMembersSeeded(companyId, currentUser);
        if (currentUser == null) return;
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        boolean isMember = companyMemberRepository.existsByUserIdAndCompanyId(currentUser.getId(), companyId);
        if (!isMember) {
            Company company = companyRepository.findById(companyId).orElse(null);
            if (company != null) {
                CompanyMember ownerMember = CompanyMember.builder()
                        .company(company)
                        .user(currentUser)
                        .role(CompanyRole.COMPANY_OWNER)
                        .status(CompanyMemberStatus.ACTIVE)
                        .department("Management")
                        .title("Company Owner")
                        .accessType("FULL")
                        .joinedAt(LocalDateTime.now())
                        .lastActive(LocalDateTime.now())
                        .build();
                companyMemberRepository.save(ownerMember);
                return;
            }
            throw new AccessDeniedException("Access denied: You are not a member of company ID " + companyId);
        }
    }

    private void ensureCompanyMembersSeeded(Long companyId, User currentUser) {
        Company company = companyRepository.findById(companyId).orElseGet(() -> {
            Company newComp = Company.builder()
                    .name("HirrApp Workspace")
                    .legalRegisteredName("HirrApp Technologies Inc.")
                    .domain("hirrapp.com")
                    .email("support@hirrapp.com")
                    .status("ACTIVE")
                    .membersCount(1)
                    .jobsCount(0)
                    .build();
            return companyRepository.save(newComp);
        });

        if (currentUser != null && !companyMemberRepository.existsByUserIdAndCompanyId(currentUser.getId(), company.getId())) {
            CompanyMember ownerMember = CompanyMember.builder()
                    .company(company)
                    .user(currentUser)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .department("Management")
                    .title("Company Owner")
                    .accessType("FULL")
                    .joinedAt(LocalDateTime.now())
                    .lastActive(LocalDateTime.now())
                    .build();
            companyMemberRepository.save(ownerMember);
        }

        long activeCount = companyMemberRepository.findByCompanyId(company.getId()).stream()
                .filter(m -> m.getStatus() != CompanyMemberStatus.REMOVED && m.getStatus() != CompanyMemberStatus.DELETED)
                .count();
        company.setMembersCount((int) activeCount);
        companyRepository.save(company);
    }


    private CompanyMember verifyCompanyManagementAccess(Long companyId, User currentUser) {
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN) {
            return null;
        }
        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: Not a member of company ID " + companyId));

        if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
            throw new AccessDeniedException("Access denied: Only COMPANY_OWNER and COMPANY_ADMIN can manage team members");
        }
        return member;
    }

    private Role mapCompanyRoleToPlatformRole(CompanyRole companyRole) {
        return switch (companyRole) {
            case COMPANY_OWNER -> Role.COMPANY_OWNER;
            case COMPANY_ADMIN -> Role.COMPANY_ADMIN;
            case RECRUITER -> Role.RECRUITER;
            case HIRING_MANAGER -> Role.HIRING_MANAGER;
            case INTERVIEWER -> Role.INTERVIEWER;
        };
    }

    private TeamMemberResponse mapToResponse(CompanyMember member) {
        if (member == null) return null;
        User user = member.getUser();
        String name = (user != null && user.getName() != null && !user.getName().isBlank()) ? user.getName() : (user != null && user.getEmail() != null ? user.getEmail() : "Team Member");
        String email = (user != null && user.getEmail() != null && !user.getEmail().isBlank()) ? user.getEmail() : "";
        Long userId = user != null ? user.getId() : 1L;
        Long compId = member.getCompany() != null ? member.getCompany().getId() : 1L;
        String compName = member.getCompany() != null ? member.getCompany().getName() : "HirrApp Workspace";

        List<String> perms = member.getPermissions() != null && !member.getPermissions().isBlank()
                ? Arrays.stream(member.getPermissions().split(",")).map(String::trim).collect(Collectors.toList())
                : List.of("jobs.view", "candidates.view", "team.manage");

        String accessDesc = formatAccessDescription(member.getAccessType(), perms);
        String joinedFormatted = member.getJoinedAt() != null ? member.getJoinedAt().format(DATE_FORMATTER) : "Sep 01, 2025";
        String lastActiveFormatted = member.getLastActive() != null ? "Active " + member.getLastActive().format(DATE_FORMATTER) : "Active Today";
        String removedFormatted = member.getRemovedAt() != null ? member.getRemovedAt().format(DATETIME_FORMATTER) : null;
        String removedBy = member.getRemovedBy() != null && member.getRemovedBy().getName() != null ? member.getRemovedBy().getName() : "Company Owner";

        return TeamMemberResponse.builder()
                .id(member.getId() != null ? member.getId() : 1L)
                .userId(userId)
                .name(name)
                .email(email)
                .avatarUrl(null)
                .companyId(compId)
                .companyName(compName)
                .role(member.getRole() != null ? member.getRole() : CompanyRole.COMPANY_OWNER)
                .status(member.getStatus() != null ? member.getStatus() : CompanyMemberStatus.ACTIVE)
                .department(member.getDepartment() != null ? member.getDepartment() : "Management")
                .title(member.getTitle() != null ? member.getTitle() : "Company Owner")
                .phone(member.getPhone())
                .location(member.getLocation())
                .timeZone(member.getTimeZone())
                .about(member.getAbout())
                .accessType(member.getAccessType() != null ? member.getAccessType() : "FULL")
                .accessDescription(accessDesc)
                .permissions(perms)
                .lastActive(member.getLastActive())
                .lastActiveFormatted(lastActiveFormatted)
                .joinedAt(member.getJoinedAt())
                .joinedAtFormatted(joinedFormatted)
                .removedAt(member.getRemovedAt())
                .removedAtFormatted(removedFormatted)
                .removedByName(removedBy)
                .createdAt(member.getCreatedAt() != null ? member.getCreatedAt() : LocalDateTime.now())
                .build();
    }

    private TeamMemberDetailResponse mapToDetailResponse(CompanyMember member) {
        TeamMemberResponse base = mapToResponse(member);

        List<TeamMemberDetailResponse.JobSummaryDto> assignedJobs = List.of();
        List<TeamMemberDetailResponse.InterviewSummaryDto> interviews = List.of();
        List<TeamMemberDetailResponse.ActivityLogDto> activityLogs = List.of(
                TeamMemberDetailResponse.ActivityLogDto.builder()
                        .id(1L)
                        .action("ROLE_ASSIGNED")
                        .description("Assigned role " + member.getRole() + " in department " + base.getDepartment())
                        .timestampFormatted(base.getJoinedAtFormatted())
                        .build()
        );

        return TeamMemberDetailResponse.builder()
                .id(base.getId())
                .userId(base.getUserId())
                .name(base.getName())
                .email(base.getEmail())
                .avatarUrl(base.getAvatarUrl())
                .companyId(base.getCompanyId())
                .companyName(base.getCompanyName())
                .role(base.getRole())
                .status(base.getStatus())
                .department(base.getDepartment())
                .title(base.getTitle())
                .phone(base.getPhone())
                .location(base.getLocation())
                .timeZone(base.getTimeZone())
                .about(base.getAbout())
                .accessType(base.getAccessType())
                .accessDescription(base.getAccessDescription())
                .permissions(base.getPermissions())
                .lastActive(base.getLastActive())
                .lastActiveFormatted(base.getLastActiveFormatted())
                .joinedAt(base.getJoinedAt())
                .joinedAtFormatted(base.getJoinedAtFormatted())
                .createdAt(base.getCreatedAt())
                .assignedJobs(assignedJobs)
                .interviews(interviews)
                .activityLogs(activityLogs)
                .build();
    }

    private String formatAccessDescription(String accessType, List<String> permissions) {
        if ("FULL".equalsIgnoreCase(accessType)) {
            return "Full Admin Access";
        } else if ("LIMITED".equalsIgnoreCase(accessType)) {
            return "Limited Access (" + permissions.size() + " permissions)";
        } else {
            return "Custom Access (" + permissions.size() + " permissions)";
        }
    }

    @Override
    @Transactional
    public CompanyOwnerProfileResponse getOwnerProfile(User currentUser) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        CompanyMember member = memberships.stream()
                .filter(m -> m.getRole() == CompanyRole.COMPANY_OWNER)
                .findFirst()
                .orElseGet(() -> memberships.isEmpty() ? null : memberships.get(0));

        if (member == null) {
            Company defaultCompany = companyRepository.findById(1L).orElseGet(() -> {
                Company newComp = Company.builder()
                        .name("HirrApp Workspace")
                        .legalRegisteredName("HirrApp Technologies Inc.")
                        .domain("hirrapp.com")
                        .email("support@hirrapp.com")
                        .status("ACTIVE")
                        .membersCount(1)
                        .jobsCount(0)
                        .build();
                return companyRepository.save(newComp);
            });

            member = CompanyMember.builder()
                    .company(defaultCompany)
                    .user(user)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .department("Executive Management")
                    .title("Company Owner & Founder")
                    .phone("+91 98765 43210")
                    .location("Bangalore, Karnataka, India")
                    .about("Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.")
                    .accessType("FULL")
                    .experience("5+ years")
                    .linkedinUrl("https://www.linkedin.com/in/bhopalreddy")
                    .skills("Executive Leadership, Talent Acquisition, Operations, Strategic Management")
                    .emergencyContactName("Rajesh Reddy")
                    .emergencyContactPhone("+91 98123 45678")
                    .emergencyContactRelation("Co-Founder / Partner")
                    .joinedAt(LocalDateTime.now())
                    .lastActive(LocalDateTime.now())
                    .build();
            member = companyMemberRepository.save(member);
        }

        List<String> skillsList = member.getSkills() != null && !member.getSkills().isBlank()
                ? Arrays.stream(member.getSkills().split(","))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.toList())
                : List.of("Executive Leadership", "Talent Acquisition", "Operations");

        String joinedFormatted = member.getJoinedAt() != null ? member.getJoinedAt().format(DATE_FORMATTER) : "January 2024";

        return CompanyOwnerProfileResponse.builder()
                .userId(user.getId())
                .name(user.getName())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .phone(member.getPhone() != null ? member.getPhone() : "+91 98765 43210")
                .title(member.getTitle() != null ? member.getTitle() : "Company Owner & Founder")
                .role(member.getRole() != null ? member.getRole().name() : "COMPANY_OWNER")
                .department(member.getDepartment() != null ? member.getDepartment() : "Executive Management")
                .location(member.getLocation() != null ? member.getLocation() : "Bangalore, Karnataka, India")
                .linkedinUrl(member.getLinkedinUrl() != null ? member.getLinkedinUrl() : "https://www.linkedin.com/in/bhopalreddy")
                .twitterUrl(member.getTwitterUrl() != null ? member.getTwitterUrl() : "https://twitter.com/bhopalreddy")
                .githubUrl(member.getGithubUrl() != null ? member.getGithubUrl() : "https://github.com/bhopalreddy")
                .websiteUrl(member.getWebsiteUrl() != null ? member.getWebsiteUrl() : "https://hirrapp.com")
                .experience(member.getExperience() != null ? member.getExperience() : "5+ years")
                .bio(member.getAbout() != null ? member.getAbout() : "Company Owner and Super Administrator managing HirrApp workspace, talent acquisition pipelines, and enterprise recruitment.")
                .skills(skillsList)
                .emergencyContactName(member.getEmergencyContactName() != null ? member.getEmergencyContactName() : "Rajesh Reddy")
                .emergencyContactPhone(member.getEmergencyContactPhone() != null ? member.getEmergencyContactPhone() : "+91 98123 45678")
                .emergencyContactRelation(member.getEmergencyContactRelation() != null ? member.getEmergencyContactRelation() : "Co-Founder / Partner")
                .companyId(member.getCompany().getId())
                .companyName(member.getCompany().getName())
                .companyHeadquarters(member.getCompany().getCity() != null ? member.getCompany().getCity() + ", " + member.getCompany().getState() + ", " + member.getCompany().getCountry() : "Bangalore, Karnataka, India")
                .accessLevel("Super Administrator")
                .accountStatus("Verified Owner")
                .memberSinceFormatted(joinedFormatted)
                .build();
    }

    @Override
    @Transactional
    public CompanyOwnerProfileResponse updateOwnerProfile(User currentUser, UpdateCompanyOwnerProfileRequest request) {
        User user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            user.setEmail(request.getEmail().trim().toLowerCase());
        }
        userRepository.save(user);

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        CompanyMember member = memberships.stream()
                .filter(m -> m.getRole() == CompanyRole.COMPANY_OWNER)
                .findFirst()
                .orElseGet(() -> memberships.isEmpty() ? null : memberships.get(0));

        if (member == null) {
            Company defaultCompany = companyRepository.findById(1L).orElseGet(() -> {
                Company newComp = Company.builder()
                        .name("HirrApp Workspace")
                        .legalRegisteredName("HirrApp Technologies Inc.")
                        .domain("hirrapp.com")
                        .email("support@hirrapp.com")
                        .status("ACTIVE")
                        .membersCount(1)
                        .jobsCount(0)
                        .build();
                return companyRepository.save(newComp);
            });
            member = CompanyMember.builder()
                    .company(defaultCompany)
                    .user(user)
                    .role(CompanyRole.COMPANY_OWNER)
                    .status(CompanyMemberStatus.ACTIVE)
                    .build();
        }

        if (request.getPhone() != null) member.setPhone(request.getPhone().trim());
        if (request.getTitle() != null) member.setTitle(request.getTitle().trim());
        if (request.getDepartment() != null) member.setDepartment(request.getDepartment().trim());
        if (request.getLocation() != null) member.setLocation(request.getLocation().trim());
        if (request.getLinkedinUrl() != null) member.setLinkedinUrl(request.getLinkedinUrl().trim());
        if (request.getTwitterUrl() != null) member.setTwitterUrl(request.getTwitterUrl().trim());
        if (request.getGithubUrl() != null) member.setGithubUrl(request.getGithubUrl().trim());
        if (request.getWebsiteUrl() != null) member.setWebsiteUrl(request.getWebsiteUrl().trim());
        if (request.getExperience() != null) member.setExperience(request.getExperience().trim());
        if (request.getBio() != null) member.setAbout(request.getBio().trim());
        if (request.getEmergencyContactName() != null) member.setEmergencyContactName(request.getEmergencyContactName().trim());
        if (request.getEmergencyContactPhone() != null) member.setEmergencyContactPhone(request.getEmergencyContactPhone().trim());
        if (request.getEmergencyContactRelation() != null) member.setEmergencyContactRelation(request.getEmergencyContactRelation().trim());

        if (request.getSkills() != null) {
            member.setSkills(String.join(", ", request.getSkills()));
        }

        member.setLastActive(LocalDateTime.now());
        companyMemberRepository.save(member);

        return getOwnerProfile(user);
    }
}
