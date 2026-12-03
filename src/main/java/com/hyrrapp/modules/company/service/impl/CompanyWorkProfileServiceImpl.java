package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyWorkProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateMemberWorkProfileAdminRequest;
import com.hyrrapp.modules.company.dto.UpdateMyCompanyWorkProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.entity.Department;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.repository.DepartmentRepository;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.company.service.CompanyWorkProfileService;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyWorkProfileServiceImpl implements CompanyWorkProfileService {

    private final CompanyMemberRepository companyMemberRepository;
    private final DepartmentRepository departmentRepository;
    private final UserProfileRepository userProfileRepository;
    private final CompanyActivityLogService activityLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    public void setUserPreferenceRepository(com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository) {
        this.userPreferenceRepository = userPreferenceRepository;
    }

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    @Override
    @Transactional(readOnly = true)
    public CompanyWorkProfileResponse getMyWorkProfile(Long companyId, User currentUser) {
        if (companyId == null || currentUser == null) {
            throw new BadRequestException("Company ID and authenticated user are required");
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Work profile not found for user in specified company"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Membership is not active in this company");
        }

        return mapToWorkProfileResponse(member, true);
    }

    @Override
    @Transactional
    public CompanyWorkProfileResponse updateMyWorkProfile(Long companyId, UpdateMyCompanyWorkProfileRequest request, User currentUser) {
        if (companyId == null || currentUser == null || request == null) {
            throw new BadRequestException("Company ID, authenticated user, and update request are required");
        }

        CompanyMember member = companyMemberRepository.findByUserIdAndCompanyId(currentUser.getId(), companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Work profile not found for user in specified company"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new AccessDeniedException("Cannot update work profile for an inactive company membership");
        }

        // Apply permitted self-service work-profile updates
        if (request.getTitle() != null) {
            member.setTitle(request.getTitle().trim());
        }

        // Department handling
        if (request.getDepartmentId() != null) {
            Department dept = departmentRepository.findByIdAndCompanyId(request.getDepartmentId(), companyId)
                    .orElseThrow(() -> new BadRequestException("Department does not exist or belong to this company"));
            member.setDepartmentId(dept.getId());
            member.setDepartment(dept.getName());
        } else if (request.getDepartment() != null) {
            member.setDepartment(request.getDepartment().trim());
        }

        // Work email: Belongs to CompanyMember, never overwrites User.email
        if (request.getWorkEmail() != null) {
            member.setWorkEmail(request.getWorkEmail().trim());
        }

        // Work phone: Belongs to CompanyMember, never overwrites UserProfile.phone
        if (request.getWorkPhone() != null) {
            member.setPhone(request.getWorkPhone().trim());
        }

        if (request.getLocation() != null) {
            member.setLocation(request.getLocation().trim());
        }

        if (request.getTimeZone() != null) {
            member.setTimeZone(request.getTimeZone().trim());
        }

        if (request.getAbout() != null) {
            member.setAbout(request.getAbout().trim());
        }

        if (request.getEmploymentType() != null) {
            member.setEmploymentType(request.getEmploymentType().trim());
        }

        if (request.getLinkedinUrl() != null) {
            member.setLinkedinUrl(request.getLinkedinUrl().trim());
        }

        if (request.getTwitterUrl() != null) {
            member.setTwitterUrl(request.getTwitterUrl().trim());
        }

        if (request.getGithubUrl() != null) {
            member.setGithubUrl(request.getGithubUrl().trim());
        }

        if (request.getWebsiteUrl() != null) {
            member.setWebsiteUrl(request.getWebsiteUrl().trim());
        }

        if (request.getExperience() != null) {
            member.setExperience(request.getExperience().trim());
        }

        if (request.getSkills() != null) {
            member.setSkills(String.join(", ", request.getSkills()));
        }

        if (request.getEmergencyContactName() != null) {
            member.setEmergencyContactName(request.getEmergencyContactName().trim());
        }

        if (request.getEmergencyContactPhone() != null) {
            member.setEmergencyContactPhone(request.getEmergencyContactPhone().trim());
        }

        if (request.getEmergencyContactRelation() != null) {
            member.setEmergencyContactRelation(request.getEmergencyContactRelation().trim());
        }

        member.setLastActive(LocalDateTime.now());
        CompanyMember saved = companyMemberRepository.save(member);

        String memberName = currentUser.getName() != null ? currentUser.getName() : currentUser.getEmail();
        activityLogService.logActivity(companyId, currentUser, "WORK_PROFILE_UPDATED",
                "Updated personal work profile for " + memberName,
                "Department: " + saved.getDepartment() + ", Title: " + saved.getTitle(),
                saved.getWorkEmail() != null ? saved.getWorkEmail() : currentUser.getEmail(),
                saved.getRole().name());

        return mapToWorkProfileResponse(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyWorkProfileResponse getMemberWorkProfile(Long companyId, Long memberId, User currentUser) {
        if (companyId == null || memberId == null || currentUser == null) {
            throw new BadRequestException("Company ID, member ID, and user context are required");
        }

        // Verify calling user is an authorized member of the company (or platform super admin)
        boolean isSuperAdmin = currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN;
        CompanyMember viewerMembership = companyMemberRepository.findByUserIdAndCompanyId(currentUser.getId(), companyId)
                .orElse(null);

        if (!isSuperAdmin && (viewerMembership == null || viewerMembership.getStatus() != CompanyMemberStatus.ACTIVE)) {
            throw new AccessDeniedException("Access denied: You are not an active member of this company");
        }

        CompanyMember target = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Company member not found with ID: " + memberId));

        if (!target.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        boolean canViewEmergencyContacts = isSuperAdmin ||
                (viewerMembership != null && (viewerMembership.getId().equals(target.getId()) ||
                        viewerMembership.getRole() == CompanyRole.COMPANY_OWNER ||
                        viewerMembership.getRole() == CompanyRole.COMPANY_ADMIN));

        return mapToWorkProfileResponse(target, canViewEmergencyContacts);
    }

    @Override
    @Transactional
    public CompanyWorkProfileResponse updateMemberWorkProfileByAdmin(Long companyId, Long memberId, UpdateMemberWorkProfileAdminRequest request, User currentUser) {
        if (companyId == null || memberId == null || currentUser == null || request == null) {
            throw new BadRequestException("Company ID, member ID, user context, and update request are required");
        }

        boolean isSuperAdmin = currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN;
        CompanyMember actorMembership = companyMemberRepository.findByUserIdAndCompanyId(currentUser.getId(), companyId)
                .orElse(null);

        if (!isSuperAdmin) {
            if (actorMembership == null || actorMembership.getStatus() != CompanyMemberStatus.ACTIVE) {
                throw new AccessDeniedException("Access denied: You are not an active member of this company");
            }
            if (actorMembership.getRole() != CompanyRole.COMPANY_OWNER && actorMembership.getRole() != CompanyRole.COMPANY_ADMIN) {
                throw new AccessDeniedException("Access denied: Administrative privileges required to update other members' work profiles");
            }
        }

        CompanyMember target = companyMemberRepository.findById(memberId)
                .orElseThrow(() -> new ResourceNotFoundException("Company member not found with ID: " + memberId));

        if (!target.getCompany().getId().equals(companyId)) {
            throw new BadRequestException("Member does not belong to specified company");
        }

        if (target.getRole() == CompanyRole.COMPANY_OWNER) {
            if (!isSuperAdmin && (actorMembership == null || actorMembership.getRole() != CompanyRole.COMPANY_OWNER)) {
                throw new AccessDeniedException("Only a Company Owner can modify a Company Owner's profile");
            }
        }

        if (request.getRole() != null) {
            if (request.getRole() == CompanyRole.COMPANY_OWNER && target.getRole() != CompanyRole.COMPANY_OWNER) {
                throw new AccessDeniedException("Ownership can only be granted through the ownership-transfer workflow");
            }
            if (!isSuperAdmin && actorMembership != null && actorMembership.getId().equals(target.getId()) && request.getRole() != target.getRole()) {
                throw new AccessDeniedException("You cannot modify your own company role via work profile updates");
            }
            target.setRole(request.getRole());
        }

        if (request.getStatus() != null) {
            if (!isSuperAdmin && actorMembership != null && actorMembership.getId().equals(target.getId()) && request.getStatus() != target.getStatus()) {
                throw new AccessDeniedException("You cannot modify your own membership status");
            }
            target.setStatus(request.getStatus());
        }

        if (request.getTitle() != null) {
            target.setTitle(request.getTitle().trim());
        }

        // Department
        if (request.getDepartmentId() != null) {
            Department dept = departmentRepository.findByIdAndCompanyId(request.getDepartmentId(), companyId)
                    .orElseThrow(() -> new BadRequestException("Department does not exist or belong to this company"));
            target.setDepartmentId(dept.getId());
            target.setDepartment(dept.getName());
        } else if (request.getDepartment() != null) {
            target.setDepartment(request.getDepartment().trim());
        }

        if (request.getEmploymentType() != null) {
            target.setEmploymentType(request.getEmploymentType().trim());
        }

        if (request.getWorkEmail() != null) {
            target.setWorkEmail(request.getWorkEmail().trim());
        }

        if (request.getWorkPhone() != null) {
            target.setPhone(request.getWorkPhone().trim());
        }

        if (request.getLocation() != null) {
            target.setLocation(request.getLocation().trim());
        }

        if (request.getTimeZone() != null) {
            target.setTimeZone(request.getTimeZone().trim());
        }

        if (request.getAbout() != null) {
            target.setAbout(request.getAbout().trim());
        }

        // Reporting relationship validation
        if (request.getReportsToMemberId() != null) {
            if (request.getReportsToMemberId().equals(target.getId())) {
                throw new BadRequestException("A member cannot report to themselves");
            }
            CompanyMember manager = companyMemberRepository.findById(request.getReportsToMemberId())
                    .orElseThrow(() -> new ResourceNotFoundException("Reporting manager not found with ID: " + request.getReportsToMemberId()));
            if (!manager.getCompany().getId().equals(companyId)) {
                throw new BadRequestException("Reporting manager must belong to the same company");
            }

            // Check circular reporting: If manager reports to target
            if (manager.getReportsTo() != null && Objects.equals(manager.getReportsTo().getId(), target.getId())) {
                throw new BadRequestException("Circular reporting relationship detected: Manager already reports to this member");
            }

            target.setReportsTo(manager);
        }

        if (request.getAccessType() != null) {
            target.setAccessType(request.getAccessType().trim());
        }

        if (request.getPermissions() != null && !request.getPermissions().isEmpty()) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "Direct membership permission changes are not supported; use the canonical permission assignment workflow");
        }

        if (request.getLinkedinUrl() != null) {
            target.setLinkedinUrl(request.getLinkedinUrl().trim());
        }

        if (request.getTwitterUrl() != null) {
            target.setTwitterUrl(request.getTwitterUrl().trim());
        }

        if (request.getGithubUrl() != null) {
            target.setGithubUrl(request.getGithubUrl().trim());
        }

        if (request.getWebsiteUrl() != null) {
            target.setWebsiteUrl(request.getWebsiteUrl().trim());
        }

        if (request.getExperience() != null) {
            target.setExperience(request.getExperience().trim());
        }

        if (request.getSkills() != null) {
            target.setSkills(String.join(", ", request.getSkills()));
        }

        if (request.getEmergencyContactName() != null) {
            target.setEmergencyContactName(request.getEmergencyContactName().trim());
        }

        if (request.getEmergencyContactPhone() != null) {
            target.setEmergencyContactPhone(request.getEmergencyContactPhone().trim());
        }

        if (request.getEmergencyContactRelation() != null) {
            target.setEmergencyContactRelation(request.getEmergencyContactRelation().trim());
        }

        CompanyMember saved = companyMemberRepository.save(target);

        String targetName = saved.getUser() != null ? saved.getUser().getName() : "Team Member";
        activityLogService.logActivity(companyId, currentUser, "MEMBER_WORK_PROFILE_UPDATED",
                "Administrative work profile update for " + targetName,
                "Role: " + saved.getRole() + ", Dept: " + saved.getDepartment() + ", Title: " + saved.getTitle(),
                saved.getWorkEmail() != null ? saved.getWorkEmail() : (saved.getUser() != null ? saved.getUser().getEmail() : null),
                saved.getRole().name());

        return mapToWorkProfileResponse(saved, true);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyWorkProfileResponse> getAllMyWorkProfiles(User currentUser) {
        if (currentUser == null) {
            throw new BadRequestException("User context required");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId());
        return memberships.stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .map(m -> mapToWorkProfileResponse(m, true))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyWorkProfileResponse getRecruiterDefaultWorkProfile(User currentUser) {
        if (currentUser == null) {
            throw new BadRequestException("User context required");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new ResourceNotFoundException("No active company memberships found for current user");
        }

        // Prefer membership in active company context if set, else prefer RECRUITER role
        CompanyMember recruiterMember = null;
        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(currentUser.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                recruiterMember = memberships.stream()
                        .filter(m -> m.getCompany().getId().equals(activeCompanyId))
                        .findFirst()
                        .orElse(null);
            }
        }

        if (recruiterMember == null) {
            recruiterMember = memberships.stream()
                    .filter(m -> m.getRole() == CompanyRole.RECRUITER)
                    .findFirst()
                    .orElse(memberships.get(0));
        }

        return mapToWorkProfileResponse(recruiterMember, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyWorkProfileResponse getInterviewerDefaultWorkProfile(User currentUser) {
        if (currentUser == null) {
            throw new BadRequestException("User context required");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new ResourceNotFoundException("No active company memberships found for current user");
        }

        // Prefer membership in active company context if set, else prefer INTERVIEWER role
        CompanyMember interviewerMember = null;
        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(currentUser.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                interviewerMember = memberships.stream()
                        .filter(m -> m.getCompany().getId().equals(activeCompanyId))
                        .findFirst()
                        .orElse(null);
            }
        }

        if (interviewerMember == null) {
            interviewerMember = memberships.stream()
                    .filter(m -> m.getRole() == CompanyRole.INTERVIEWER)
                    .findFirst()
                    .orElse(memberships.get(0));
        }

        return mapToWorkProfileResponse(interviewerMember, true);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyWorkProfileResponse getHiringManagerDefaultWorkProfile(User currentUser) {
        if (currentUser == null) {
            throw new BadRequestException("User context required");
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            throw new ResourceNotFoundException("No active company memberships found for current user");
        }

        // Prefer membership in active company context if set, else prefer HIRING_MANAGER role
        CompanyMember hmMember = null;
        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(currentUser.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                hmMember = memberships.stream()
                        .filter(m -> m.getCompany().getId().equals(activeCompanyId))
                        .findFirst()
                        .orElse(null);
            }
        }

        if (hmMember == null) {
            hmMember = memberships.stream()
                    .filter(m -> m.getRole() == CompanyRole.HIRING_MANAGER)
                    .findFirst()
                    .orElse(memberships.get(0));
        }

        return mapToWorkProfileResponse(hmMember, true);
    }

    private CompanyWorkProfileResponse mapToWorkProfileResponse(CompanyMember member, boolean includeEmergencyContacts) {
        User user = member.getUser();
        UserProfile userProfile = user != null ? userProfileRepository.findByUserId(user.getId()).orElse(null) : null;

        String personalName = user != null && user.getName() != null && !user.getName().isBlank()
                ? user.getName()
                : (userProfile != null && userProfile.getFirstName() != null
                        ? userProfile.getFirstName() + " " + (userProfile.getLastName() != null ? userProfile.getLastName() : "")
                        : "Team Member");

        String personalEmail = user != null ? user.getEmail() : null;
        String personalAvatarUrl = userProfile != null ? userProfile.getProfilePhotoUrl() : null;

        List<String> perms = member.getPermissions() != null && !member.getPermissions().isBlank()
                ? Arrays.stream(member.getPermissions().split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList())
                : List.of();

        List<String> skillsList = member.getSkills() != null && !member.getSkills().isBlank()
                ? Arrays.stream(member.getSkills().split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList())
                : List.of();

        Long reportsToId = member.getReportsTo() != null ? member.getReportsTo().getId() : null;
        String reportsToName = member.getReportsTo() != null && member.getReportsTo().getUser() != null
                ? member.getReportsTo().getUser().getName()
                : null;
        String reportsToTitle = member.getReportsTo() != null ? member.getReportsTo().getTitle() : null;

        String workEmail = member.getWorkEmail() != null && !member.getWorkEmail().isBlank()
                ? member.getWorkEmail()
                : personalEmail;

        String joinedFormatted = member.getJoinedAt() != null ? member.getJoinedAt().format(DATE_FORMATTER) : null;
        String lastActiveFormatted = member.getLastActive() != null ? member.getLastActive().format(DATE_FORMATTER) : null;

        return CompanyWorkProfileResponse.builder()
                .membershipId(member.getId())
                .userId(user != null ? user.getId() : null)
                .companyId(member.getCompany() != null ? member.getCompany().getId() : null)
                .companyName(member.getCompany() != null ? member.getCompany().getName() : null)
                .companyLogoUrl(member.getCompany() != null ? member.getCompany().getLogoUrl() : null)
                .role(member.getRole())
                .status(member.getStatus())
                .personalName(personalName)
                .personalEmail(personalEmail)
                .personalAvatarUrl(personalAvatarUrl)
                .title(member.getTitle() != null ? member.getTitle() : member.getRole().name())
                .department(member.getDepartment() != null ? member.getDepartment() : "General")
                .departmentId(member.getDepartmentId())
                .workEmail(workEmail)
                .workPhone(member.getPhone())
                .location(member.getLocation())
                .timeZone(member.getTimeZone())
                .about(member.getAbout())
                .employmentType(member.getEmploymentType() != null ? member.getEmploymentType() : "FULL_TIME")
                .reportsToMemberId(reportsToId)
                .reportsToMemberName(reportsToName)
                .reportsToMemberTitle(reportsToTitle)
                .accessType(member.getAccessType() != null ? member.getAccessType() : "FULL")
                .permissions(perms)
                .linkedinUrl(member.getLinkedinUrl())
                .twitterUrl(member.getTwitterUrl())
                .githubUrl(member.getGithubUrl())
                .websiteUrl(member.getWebsiteUrl())
                .experience(member.getExperience())
                .skills(skillsList)
                .emergencyContactName(includeEmergencyContacts ? member.getEmergencyContactName() : null)
                .emergencyContactPhone(includeEmergencyContacts ? member.getEmergencyContactPhone() : null)
                .emergencyContactRelation(includeEmergencyContacts ? member.getEmergencyContactRelation() : null)
                .joinedAt(member.getJoinedAt())
                .joinedAtFormatted(joinedFormatted)
                .lastActive(member.getLastActive())
                .lastActiveFormatted(lastActiveFormatted)
                .updatedAt(member.getUpdatedAt())
                .build();
    }
}
