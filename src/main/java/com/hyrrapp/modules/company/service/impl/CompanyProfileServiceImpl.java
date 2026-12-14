package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.UpdateCompanyProfileRequest;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.company.service.CompanyProfileService;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class CompanyProfileServiceImpl implements CompanyProfileService {

    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService accessPolicyService;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final InterviewRepository interviewRepository;

    @Autowired(required = false)
    private ProfileIdentityService profileIdentityService;

    @Autowired(required = false)
    private com.hyrrapp.modules.preference.repository.UserPreferenceRepository userPreferenceRepository;

    @Override
    @Transactional(readOnly = true)
    public CompanyProfileResponse getMyCompanyProfile(UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }

        User user = userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .toList();

        if (memberships.isEmpty()) {
            if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
                Company company = companyRepository.findAll().stream()
                        .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                        .findFirst()
                        .orElseThrow(() -> new ResourceNotFoundException("No active company found in system"));
                return buildProfileResponse(company, principal);
            }
            throw new ResourceNotFoundException("No active company membership found for the authenticated user");
        }

        CompanyMember primaryMember = null;
        if (userPreferenceRepository != null) {
            Long activeCompanyId = userPreferenceRepository.findByUserId(user.getId())
                    .map(com.hyrrapp.modules.preference.entity.UserPreference::getActiveCompanyId)
                    .orElse(null);
            if (activeCompanyId != null) {
                primaryMember = memberships.stream()
                        .filter(m -> m.getCompany().getId().equals(activeCompanyId))
                        .findFirst()
                        .orElse(null);
            }
        }

        if (primaryMember == null) {
            // Prefer OWNER or ADMIN role if member of multiple companies
            primaryMember = memberships.stream()
                    .filter(m -> m.getRole() == CompanyRole.COMPANY_OWNER || m.getRole() == CompanyRole.COMPANY_ADMIN)
                    .findFirst()
                    .orElse(memberships.get(0));
        }

        Company company = primaryMember.getCompany();
        if (company == null || Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new ResourceNotFoundException("Company associated with this membership is unavailable or deleted");
        }

        return buildProfileResponse(company, principal);
    }

    @Override
    @Transactional(readOnly = true)
    public CompanyProfileResponse getCompanyProfile(Long companyId, UserPrincipal principal) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required");
        }

        accessPolicyService.enforceCompanyMembership(companyId);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }

        return buildProfileResponse(company, principal);
    }

    @Override
    @Transactional
    public CompanyProfileResponse updateCompanyProfile(Long companyId, UpdateCompanyProfileRequest req, UserPrincipal principal) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required");
        }

        accessPolicyService.enforceCompanyMembership(companyId,
                CompanyRole.COMPANY_OWNER,
                CompanyRole.COMPANY_ADMIN);

        Company company = companyRepository.findById(companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));

        if (Boolean.TRUE.equals(company.getDeleted()) || "DELETED".equalsIgnoreCase(company.getStatus())) {
            throw new ResourceNotFoundException("Company not found with id: " + companyId);
        }

        // Update strictly allowed core profile fields
        if (req.getName() != null && !req.getName().isBlank()) {
            company.setName(req.getName().trim());
        }
        if (req.getLegalRegisteredName() != null) {
            company.setLegalRegisteredName(req.getLegalRegisteredName().trim());
        }
        if (req.getTagline() != null) {
            company.setTagline(req.getTagline().trim());
        }
        if (req.getDescription() != null) {
            company.setDescription(req.getDescription().trim());
        }
        if (req.getIndustry() != null) {
            company.setIndustry(req.getIndustry().trim());
        }
        if (req.getCompanySize() != null) {
            company.setCompanySize(req.getCompanySize().trim());
        }
        if (req.getFoundedYear() != null) {
            company.setFoundedYear(req.getFoundedYear());
        }
        if (req.getCompanyType() != null) {
            company.setCompanyType(req.getCompanyType().trim());
        }
        if (req.getWebsite() != null) {
            company.setWebsite(req.getWebsite().trim());
        }
        if (req.getEmail() != null) {
            company.setEmail(req.getEmail().trim());
        }
        if (req.getPhone() != null) {
            company.setPhone(req.getPhone().trim());
        }
        if (req.getAddress() != null) {
            company.setAddress(req.getAddress().trim());
        }
        if (req.getCity() != null) {
            company.setCity(req.getCity().trim());
        }
        if (req.getState() != null) {
            company.setState(req.getState().trim());
        }
        if (req.getCountry() != null) {
            company.setCountry(req.getCountry().trim());
        }
        if (req.getPostalCode() != null) {
            company.setPostalCode(req.getPostalCode().trim());
        }
        if (req.getBusinessRegistrationNo() != null) {
            company.setBusinessRegistrationNo(req.getBusinessRegistrationNo().trim());
        }
        if (req.getTaxIdEin() != null) {
            company.setTaxIdEin(req.getTaxIdEin().trim());
        }
        if (req.getLinkedinUrl() != null) {
            company.setSocialLinkedin(req.getLinkedinUrl().trim());
        }
        if (req.getTwitterUrl() != null) {
            company.setSocialTwitter(req.getTwitterUrl().trim());
        }
        if (req.getInstagramUrl() != null) {
            company.setSocialInstagram(req.getInstagramUrl().trim());
        }
        if (req.getYoutubeUrl() != null) {
            company.setSocialYoutube(req.getYoutubeUrl().trim());
        }
        if (req.getGithubUrl() != null) {
            company.setSocialGithub(req.getGithubUrl().trim());
        }
        if (req.getFacebookUrl() != null) {
            company.setSocialFacebook(req.getFacebookUrl().trim());
        }
        if (req.getPrimaryBrandColor() != null) {
            company.setPrimaryBrandColor(req.getPrimaryBrandColor().trim());
        }
        if (req.getSecondaryBrandColor() != null) {
            company.setSecondaryBrandColor(req.getSecondaryBrandColor().trim());
        }
        if (req.getLogoUrl() != null) {
            company.setLogoUrl(req.getLogoUrl().trim());
        }
        if (req.getBannerUrl() != null) {
            company.setBannerUrl(req.getBannerUrl().trim());
        }

        Company saved = companyRepository.save(company);
        log.info("Company profile successfully updated for companyId: {}", companyId);
        return buildProfileResponse(saved, principal);
    }

    private CompanyProfileResponse buildProfileResponse(Company company, UserPrincipal viewerPrincipal) {
        String hq = buildHeadquarters(company);

        long activeJobsCount = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(company.getId(), "ACTIVE");
        long totalAppsCount = company.getName() != null
                ? jobApplicationRepository.countByCompanyNameIgnoreCase(company.getName())
                : 0L;
        long scheduledInterviewsCount = company.getName() != null
                ? interviewRepository.countByApplicationCompanyNameIgnoreCase(company.getName())
                : 0L;
        long teamMembersCount = companyMemberRepository.countByCompanyIdAndStatus(company.getId(),
                com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE);

        Long companyId = company.getId();
        boolean isEligible = companyId != null && profileIdentityService != null
                && profileIdentityService.isProfileEligible(ProfileType.COMPANY, companyId);
        var followStatus = (companyId != null && profileIdentityService != null)
                ? profileIdentityService.resolveViewerStatus(viewerPrincipal, ProfileType.COMPANY, companyId)
                : null;

        return CompanyProfileResponse.builder()
                .companyId(companyId)
                .name(company.getName())
                .legalRegisteredName(company.getLegalRegisteredName())
                .tagline(company.getTagline())
                .description(company.getDescription())
                .industry(company.getIndustry())
                .companySize(company.getCompanySize())
                .foundedYear(company.getFoundedYear())
                .foundedOnFormatted(company.getFoundedYear() != null ? String.valueOf(company.getFoundedYear()) : null)
                .companyType(company.getCompanyType())
                .website(company.getWebsite())
                .email(company.getEmail())
                .phone(company.getPhone())
                .address(company.getAddress())
                .city(company.getCity())
                .state(company.getState())
                .country(company.getCountry())
                .postalCode(company.getPostalCode())
                .businessRegistrationNo(company.getBusinessRegistrationNo())
                .taxIdEin(company.getTaxIdEin())
                .domain(company.getDomain())
                .createdAt(company.getCreatedAt())
                .updatedAt(company.getUpdatedAt())
                .headquarters(hq)
                .linkedinUrl(company.getSocialLinkedin())
                .twitterUrl(company.getSocialTwitter())
                .githubUrl(company.getSocialGithub())
                .websiteUrl(company.getWebsite())
                .instagramUrl(company.getSocialInstagram())
                .youtubeUrl(company.getSocialYoutube())
                .facebookUrl(company.getSocialFacebook())
                .verificationStatus(company.getVerificationStatus() != null ? company.getVerificationStatus() : "DRAFT")
                .verifiedDateFormatted(null)
                .activeJobsCount((int) activeJobsCount)
                .totalApplicationsCount((int) totalAppsCount)
                .scheduledInterviewsCount((int) scheduledInterviewsCount)
                .teamMembersCount((int) teamMembersCount)
                .logoUrl(company.getLogoUrl())
                .bannerUrl(company.getBannerUrl())
                .primaryBrandColor(company.getPrimaryBrandColor() != null ? company.getPrimaryBrandColor() : "#2563EB")
                .secondaryBrandColor(company.getSecondaryBrandColor() != null ? company.getSecondaryBrandColor() : "#0F172A")
                .profileType("COMPANY")
                .followEligible(isEligible)
                .isFollowing(followStatus != null && followStatus.isFollowing())
                .followerCount(followStatus != null ? followStatus.getFollowerCount() : 0L)
                .followingCount(followStatus != null ? followStatus.getFollowingCount() : 0L)
                .build();
    }

    private String buildHeadquarters(Company company) {
        List<String> parts = new ArrayList<>();
        if (company.getAddress() != null && !company.getAddress().isBlank()) parts.add(company.getAddress().trim());
        if (company.getCity() != null && !company.getCity().isBlank()) parts.add(company.getCity().trim());
        if (company.getState() != null && !company.getState().isBlank()) parts.add(company.getState().trim());
        if (company.getPostalCode() != null && !company.getPostalCode().isBlank()) parts.add(company.getPostalCode().trim());
        if (company.getCountry() != null && !company.getCountry().isBlank()) parts.add(company.getCountry().trim());
        return parts.isEmpty() ? null : String.join(", ", parts);
    }
}
