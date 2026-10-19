package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/companies/public")
@RequiredArgsConstructor
public class CompanyViewController {

    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final ProfileIdentityService profileIdentityService;

    @GetMapping("/{companyId}")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyById(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Company company = companyRepository.findById(companyId)
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with id: " + companyId));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company, userPrincipal)));
    }

    @GetMapping("/name/{companyName}")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyByName(@PathVariable String companyName) {
        Company company = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(companyName))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Company not found with name: " + companyName));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company)));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> searchCompanies(@RequestParam(required = false, defaultValue = "") String query) {
        List<Company> list = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                .filter(c -> query.isBlank() || (c.getName() != null && c.getName().toLowerCase().contains(query.toLowerCase())))
                .collect(Collectors.toList());

        List<CompanyProfileResponse> responses = list.stream().map(this::buildResponse).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", responses));
    }

    @GetMapping("/similar")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> getSimilarCompanies() {
        List<Company> list = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()))
                .limit(4)
                .collect(Collectors.toList());
        List<CompanyProfileResponse> similar = list.stream().map(this::buildResponse).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Similar companies retrieved successfully", similar));
    }

    private CompanyProfileResponse buildResponse(Company company) {
        return buildResponse(company, null);
    }

    private CompanyProfileResponse buildResponse(Company company, UserPrincipal viewerPrincipal) {
        long activeJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(company.getId(), "ACTIVE");

        Long companyId = company.getId();
        boolean isEligible = companyId != null && profileIdentityService != null
                && profileIdentityService.isProfileEligible(ProfileType.COMPANY, companyId);
        var followStatus = (companyId != null && profileIdentityService != null)
                ? profileIdentityService.resolveViewerStatus(viewerPrincipal, ProfileType.COMPANY, companyId)
                : null;

        List<String> hqParts = new ArrayList<>();
        if (company.getAddress() != null && !company.getAddress().isBlank()) hqParts.add(company.getAddress().trim());
        if (company.getCity() != null && !company.getCity().isBlank()) hqParts.add(company.getCity().trim());
        if (company.getState() != null && !company.getState().isBlank()) hqParts.add(company.getState().trim());
        if (company.getPostalCode() != null && !company.getPostalCode().isBlank()) hqParts.add(company.getPostalCode().trim());
        if (company.getCountry() != null && !company.getCountry().isBlank()) hqParts.add(company.getCountry().trim());
        String hq = hqParts.isEmpty() ? null : String.join(", ", hqParts);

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
                .activeJobsCount((int) activeJobs)
                .totalApplicationsCount(0)
                .scheduledInterviewsCount(0)
                .teamMembersCount(company.getMembersCount() != null ? company.getMembersCount() : 1)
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
}
