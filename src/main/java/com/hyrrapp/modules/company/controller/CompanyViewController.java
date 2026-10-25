package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.company.dto.PublicCompanyCareersResponse;
import com.hyrrapp.modules.company.dto.PublicCompanyJobDto;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping({"/api/companies/public", "/api/company/public"})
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
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found or unavailable with id: " + companyId));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company, userPrincipal)));
    }

    @GetMapping("/name/{companyName}")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyByName(
            @PathVariable String companyName,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Company company = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(companyName))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Company not found or unavailable with name: " + companyName));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company, userPrincipal)));
    }

    @GetMapping("/domain/{domain}")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyByDomain(
            @PathVariable String domain,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Company company = companyRepository.findByDomain(domain)
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found or unavailable with domain: " + domain));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company, userPrincipal)));
    }

    @GetMapping("/{companyId}/jobs")
    public ResponseEntity<ApiResponse<com.hyrrapp.modules.company.dto.PublicJobPageResponse>> getCompanyJobs(
            @PathVariable Long companyId,
            @RequestParam(required = false) String query,
            @RequestParam(required = false) String department,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) String employmentType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Company company = companyRepository.findById(companyId)
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found or unavailable with id: " + companyId));

        int pageNum = Math.max(0, page);
        int pageSize = Math.min(Math.max(1, size), 50);
        Pageable pageable = PageRequest.of(pageNum, pageSize, Sort.by(Sort.Direction.DESC, "createdAt"));

        Page<JobPosting> jobsPage = jobPostingRepository.findPublicCompanyJobs(company.getId(), query, department, location, employmentType, pageable);
        Page<PublicCompanyJobDto> dtoPage = jobsPage.map(this::toPublicJobDto);

        return ResponseEntity.ok(ApiResponse.success("Company public jobs retrieved successfully", com.hyrrapp.modules.company.dto.PublicJobPageResponse.from(dtoPage)));
    }

    @GetMapping("/{companyId}/careers")
    public ResponseEntity<ApiResponse<PublicCompanyCareersResponse>> getCompanyCareers(
            @PathVariable Long companyId,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {
        Company company = companyRepository.findById(companyId)
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .orElseThrow(() -> new ResourceNotFoundException("Company not found or unavailable with id: " + companyId));

        CompanyProfileResponse profile = buildResponse(company, userPrincipal);

        Pageable top1 = PageRequest.of(0, 1, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<JobPosting> latestJobs = jobPostingRepository.findPublicCompanyJobs(company.getId(), null, null, null, null, top1);
        PublicCompanyJobDto featuredJob = latestJobs.hasContent() ? toPublicJobDto(latestJobs.getContent().get(0)) : null;

        List<JobPosting> allActive = jobPostingRepository.findByCompanyId(company.getId()).stream()
                .filter(j -> j.getStatus() == null || "ACTIVE".equalsIgnoreCase(j.getStatus()))
                .collect(Collectors.toList());

        List<String> departments = allActive.stream()
                .map(JobPosting::getDepartment)
                .filter(d -> d != null && !d.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        List<String> locations = allActive.stream()
                .map(JobPosting::getLocation)
                .filter(l -> l != null && !l.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        List<String> employmentTypes = allActive.stream()
                .map(JobPosting::getEmploymentType)
                .filter(t -> t != null && !t.isBlank())
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        PublicCompanyCareersResponse response = PublicCompanyCareersResponse.builder()
                .company(profile)
                .featuredJob(featuredJob)
                .totalActiveJobs((long) allActive.size())
                .departments(departments)
                .locations(locations)
                .employmentTypes(employmentTypes)
                .build();

        return ResponseEntity.ok(ApiResponse.success("Careers page data retrieved successfully", response));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> searchCompanies(@RequestParam(required = false, defaultValue = "") String query) {
        List<Company> list = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
                .filter(c -> query.isBlank() || (c.getName() != null && c.getName().toLowerCase().contains(query.toLowerCase())))
                .collect(Collectors.toList());

        List<CompanyProfileResponse> responses = list.stream().map(this::buildResponse).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", responses));
    }

    @GetMapping("/similar")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> getSimilarCompanies() {
        List<Company> list = companyRepository.findAll().stream()
                .filter(c -> !Boolean.TRUE.equals(c.getDeleted()) && !"DELETED".equalsIgnoreCase(c.getStatus()) && !"SUSPENDED".equalsIgnoreCase(c.getStatus()))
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
                .businessRegistrationNo(null) // Protected: excluded from public responses to prevent private tax data leakage
                .taxIdEin(null)               // Protected: excluded from public responses to prevent private tax data leakage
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

    private PublicCompanyJobDto toPublicJobDto(JobPosting j) {
        return PublicCompanyJobDto.builder()
                .id(j.getId())
                .companyId(j.getCompanyId())
                .company(j.getCompany())
                .title(j.getTitle())
                .subtitle(j.getSubtitle())
                .location(j.getLocation())
                .employmentType(j.getEmploymentType())
                .department(j.getDepartment())
                .experienceLevel(j.getExperienceLevel())
                .salaryRange(j.getSalaryRange())
                .description(j.getDescription())
                .responsibilities(j.getResponsibilities())
                .skills(j.getSkills())
                .openingsCount(j.getOpeningsCount())
                .applicationsCount(j.getApplicationsCount())
                .applicationDeadline(j.getApplicationDeadline())
                .createdAt(j.getCreatedAt())
                .applyUrl("/app/user/job-detail/job-detail.html?id=" + j.getId())
                .build();
    }
}
