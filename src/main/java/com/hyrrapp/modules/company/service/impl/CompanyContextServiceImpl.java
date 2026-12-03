package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.config.redis.CacheInvalidationService;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyActiveContextResponse;
import com.hyrrapp.modules.company.dto.TeamMemberResponse;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyContextService;
import com.hyrrapp.modules.preference.entity.UserPreference;
import com.hyrrapp.modules.preference.repository.UserPreferenceRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyContextServiceImpl implements CompanyContextService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;
    private final UserPreferenceRepository userPreferenceRepository;
    private final CacheInvalidationService cacheInvalidationService;

    @Override
    @Transactional
    public CompanyActiveContextResponse getActiveCompanyContext(User currentUser) {
        requireEligibleUser(currentUser, "resolve active company context");

        List<CompanyMember> allMemberships = companyMemberRepository.findByUserId(currentUser.getId());

        List<CompanyMember> eligibleMemberships = allMemberships.stream()
                .filter(this::isEligibleMembership)
                .toList();

        if (eligibleMemberships.isEmpty()) {
            // Clean up any stale preference so we never retain an orphaned active company
            userPreferenceRepository.findByUserId(currentUser.getId()).ifPresent(pref -> {
                if (pref.getActiveCompanyId() != null) {
                    pref.setActiveCompanyId(null);
                    userPreferenceRepository.save(pref);
                }
            });

            return CompanyActiveContextResponse.builder()
                    .hasEligibleMemberships(false)
                    .availableCompaniesCount(0)
                    .build();
        }

        UserPreference preference = userPreferenceRepository.findByUserId(currentUser.getId())
                .orElseGet(() -> {
                    UserPreference newPref = UserPreference.builder().user(currentUser).build();
                    return userPreferenceRepository.save(newPref);
                });

        Long savedActiveCompanyId = preference.getActiveCompanyId();
        CompanyMember activeMember = null;

        if (savedActiveCompanyId != null) {
            activeMember = eligibleMemberships.stream()
                    .filter(m -> m.getCompany().getId().equals(savedActiveCompanyId))
                    .findFirst()
                    .orElse(null);
        }

        // If saved selection is invalid (revoked membership, deleted company, etc.) or not set, deterministically resolve
        if (activeMember == null) {
            activeMember = resolveDeterministicDefault(eligibleMemberships);
            preference.setActiveCompanyId(activeMember.getCompany().getId());
            userPreferenceRepository.save(preference);
            log.info("Active company context deterministically resolved to company {} for user {}",
                    activeMember.getCompany().getId(), currentUser.getId());
        }

        return buildActiveContextResponse(activeMember, eligibleMemberships.size());
    }

    @Override
    @Transactional
    public CompanyActiveContextResponse switchActiveCompanyContext(User currentUser, Long targetCompanyId) {
        requireEligibleUser(currentUser, "switch company context");
        if (targetCompanyId == null) {
            throw new BadRequestException("Target company ID is required");
        }

        Company targetCompany = companyRepository.findById(targetCompanyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with ID: " + targetCompanyId));

        if (!isEligibleCompany(targetCompany)) {
            throw new BadRequestException("Access denied: Selected company is inactive or suspended");
        }

        CompanyMember member = companyMemberRepository.findByCompanyIdAndUserId(targetCompanyId, currentUser.getId())
                .orElseThrow(() -> new UnauthorizedException("Access denied: You do not have an active membership in this company"));

        if (member.getStatus() != CompanyMemberStatus.ACTIVE) {
            throw new UnauthorizedException("Access denied: Membership status '" + member.getStatus()
                    + "' is not eligible for active company workspace access");
        }

        // Update persistent preference in user_preferences
        UserPreference preference = userPreferenceRepository.findByUserId(currentUser.getId())
                .orElseGet(() -> UserPreference.builder().user(currentUser).build());
        preference.setActiveCompanyId(targetCompanyId);
        userPreferenceRepository.save(preference);

        // Invalidate cached dashboard / recruiter / hiring manager views to prevent cross-company data leakage
        try {
            if (cacheInvalidationService != null) {
                cacheInvalidationService.invalidateUserDashboard(currentUser.getId());
            }
        } catch (Exception e) {
            log.warn("Failed to invalidate cache after company switch for user {}: {}", currentUser.getId(), e.getMessage());
        }

        List<CompanyMember> allMemberships = companyMemberRepository.findByUserId(currentUser.getId());
        long eligibleCount = allMemberships.stream()
                .filter(this::isEligibleMembership)
                .count();

        log.info("User {} successfully switched active company context to company {}", currentUser.getId(), targetCompanyId);
        return buildActiveContextResponse(member, (int) eligibleCount);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TeamMemberResponse> getMyMemberships(User currentUser) {
        requireEligibleUser(currentUser, "retrieve company memberships");

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(currentUser.getId());

        Long currentActiveCompanyId = userPreferenceRepository.findByUserId(currentUser.getId())
                .map(UserPreference::getActiveCompanyId)
                .orElse(null);

        // If no saved preference, try finding the deterministic default active company ID
        if (currentActiveCompanyId == null) {
            List<CompanyMember> eligible = memberships.stream()
                    .filter(this::isEligibleMembership)
                    .toList();
            if (!eligible.isEmpty()) {
                currentActiveCompanyId = resolveDeterministicDefault(eligible).getCompany().getId();
            }
        }

        final Long activeCompanyId = currentActiveCompanyId;

        return memberships.stream().map(m -> {
            boolean isEligible = isEligibleMembership(m);

            boolean isCurrent = activeCompanyId != null
                    && m.getCompany() != null
                    && activeCompanyId.equals(m.getCompany().getId())
                    && isEligible;

            return TeamMemberResponse.builder()
                    .id(m.getId())
                    .userId(currentUser.getId())
                    .name(currentUser.getName())
                    .email(currentUser.getEmail())
                    .avatarUrl(currentUser.getUserProfile() != null ? currentUser.getUserProfile().getProfilePhotoUrl() : null)
                    .companyId(m.getCompany().getId())
                    .companyName(m.getCompany().getName())
                    .companyLogoUrl(m.getCompany().getLogoUrl())
                    .companyStatus(m.getCompany().getStatus())
                    .role(m.getRole())
                    .status(m.getStatus())
                    .department(m.getDepartment())
                    .departmentId(m.getDepartmentId())
                    .title(m.getTitle())
                    .workEmail(m.getWorkEmail())
                    .employmentType(m.getEmploymentType())
                    .reportsToMemberId(m.getReportsTo() != null ? m.getReportsTo().getId() : null)
                    .reportsToMemberName(m.getReportsTo() != null && m.getReportsTo().getUser() != null ? m.getReportsTo().getUser().getName() : null)
                    .phone(m.getPhone())
                    .location(m.getLocation())
                    .timeZone(m.getTimeZone())
                    .about(m.getAbout())
                    .accessType(m.getAccessType())
                    .permissions(m.getPermissions() != null && !m.getPermissions().isBlank()
                            ? Arrays.asList(m.getPermissions().split(","))
                            : Collections.emptyList())
                    .joinedAt(m.getJoinedAt())
                    .createdAt(m.getCreatedAt())
                    .isCurrentContext(isCurrent)
                    .isEligibleForWorkspace(isEligible)
                    .build();
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void clearActiveCompanyContext(User currentUser) {
        requireEligibleUser(currentUser, "clear company context");
        userPreferenceRepository.findByUserId(currentUser.getId()).ifPresent(pref -> {
            pref.setActiveCompanyId(null);
            userPreferenceRepository.save(pref);
        });
    }

    private CompanyMember resolveDeterministicDefault(List<CompanyMember> eligibleMemberships) {
        // Priority 1: COMPANY_OWNER
        Optional<CompanyMember> owner = eligibleMemberships.stream()
                .filter(m -> m.getRole() == CompanyRole.COMPANY_OWNER)
                .findFirst();
        if (owner.isPresent()) return owner.get();

        // Priority 2: COMPANY_ADMIN
        Optional<CompanyMember> admin = eligibleMemberships.stream()
                .filter(m -> m.getRole() == CompanyRole.COMPANY_ADMIN)
                .findFirst();
        if (admin.isPresent()) return admin.get();

        // Priority 3: First available eligible membership
        return eligibleMemberships.get(0);
    }

    private void requireEligibleUser(User currentUser, String operation) {
        if (currentUser == null || !currentUser.isEnabled()) {
            throw new UnauthorizedException("Eligible authentication is required to " + operation);
        }
    }

    private boolean isEligibleMembership(CompanyMember member) {
        return member != null
                && member.getStatus() == CompanyMemberStatus.ACTIVE
                && isEligibleCompany(member.getCompany());
    }

    private boolean isEligibleCompany(Company company) {
        return company != null
                && !Boolean.TRUE.equals(company.getDeleted())
                && ("ACTIVE".equalsIgnoreCase(company.getStatus())
                || "APPROVED".equalsIgnoreCase(company.getStatus()));
    }

    private CompanyActiveContextResponse buildActiveContextResponse(CompanyMember member, int totalEligible) {
        List<String> perms = (member.getPermissions() != null && !member.getPermissions().isBlank())
                ? Arrays.asList(member.getPermissions().split(","))
                : Collections.emptyList();

        return CompanyActiveContextResponse.builder()
                .hasEligibleMemberships(true)
                .availableCompaniesCount(totalEligible)
                .companyId(member.getCompany().getId())
                .companyName(member.getCompany().getName())
                .companyLogoUrl(member.getCompany().getLogoUrl())
                .companyStatus(member.getCompany().getStatus())
                .membershipId(member.getId())
                .role(member.getRole())
                .membershipStatus(member.getStatus())
                .title(member.getTitle())
                .department(member.getDepartment())
                .workEmail(member.getWorkEmail())
                .permissions(perms)
                .build();
    }
}
