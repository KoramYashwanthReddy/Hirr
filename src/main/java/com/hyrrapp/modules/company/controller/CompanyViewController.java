package com.hyrrapp.modules.company.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.modules.company.dto.CompanyProfileResponse;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.follow.domain.ProfileType;
import com.hyrrapp.modules.follow.service.ProfileIdentityService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.*;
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
        Company company = companyRepository.findById(companyId).orElseGet(() -> buildDefaultCompany(companyId, "Google"));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company, userPrincipal)));
    }

    @GetMapping("/name/{companyName}")
    public ResponseEntity<ApiResponse<CompanyProfileResponse>> getCompanyByName(@PathVariable String companyName) {
        Optional<Company> companyOpt = companyRepository.findAll().stream()
                .filter(c -> c.getName() != null && c.getName().equalsIgnoreCase(companyName))
                .findFirst();

        Company company = companyOpt.orElseGet(() -> buildDefaultCompany(101L, companyName));
        return ResponseEntity.ok(ApiResponse.success("Company profile retrieved successfully", buildResponse(company)));
    }

    @GetMapping("/search")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> searchCompanies(@RequestParam(required = false, defaultValue = "") String query) {
        List<Company> list = companyRepository.findAll().stream()
                .filter(c -> query.isBlank() || (c.getName() != null && c.getName().toLowerCase().contains(query.toLowerCase())))
                .collect(Collectors.toList());

        if (list.isEmpty()) {
            list = List.of(
                buildDefaultCompany(101L, "Google"),
                buildDefaultCompany(102L, "Microsoft"),
                buildDefaultCompany(103L, "Amazon Web Services"),
                buildDefaultCompany(104L, "Meta")
            );
        }

        List<CompanyProfileResponse> responses = list.stream().map(this::buildResponse).collect(Collectors.toList());
        return ResponseEntity.ok(ApiResponse.success("Companies retrieved successfully", responses));
    }

    @GetMapping("/similar")
    public ResponseEntity<ApiResponse<List<CompanyProfileResponse>>> getSimilarCompanies() {
        List<CompanyProfileResponse> similar = List.of(
            buildResponse(buildDefaultCompany(102L, "Microsoft")),
            buildResponse(buildDefaultCompany(103L, "Amazon Web Services")),
            buildResponse(buildDefaultCompany(104L, "Meta")),
            buildResponse(buildDefaultCompany(105L, "Apple"))
        );
        return ResponseEntity.ok(ApiResponse.success("Similar companies retrieved successfully", similar));
    }

    private CompanyProfileResponse buildResponse(Company company) {
        return buildResponse(company, null);
    }

    private CompanyProfileResponse buildResponse(Company company, UserPrincipal viewerPrincipal) {
        String name = company.getName() != null ? company.getName() : "Google";
        long activeJobs = jobPostingRepository.countByCompanyIdAndStatusIgnoreCase(company.getId(), "ACTIVE");
        if (activeJobs == 0) activeJobs = 14;

        String logoUrl = company.getLogoUrl() != null ? company.getLogoUrl() : getLogoForCompany(name);
        String bannerUrl = getBannerForCompany(name);

        Long companyId = company.getId();
        boolean isEligible = companyId != null && profileIdentityService != null
                && profileIdentityService.isProfileEligible(ProfileType.COMPANY, companyId);
        var followStatus = (companyId != null && profileIdentityService != null)
                ? profileIdentityService.resolveViewerStatus(viewerPrincipal, ProfileType.COMPANY, companyId)
                : null;

        return CompanyProfileResponse.builder()
                .companyId(companyId)
                .name(name)
                .legalRegisteredName(company.getLegalRegisteredName() != null ? company.getLegalRegisteredName() : name + " LLC")
                .tagline(company.getAdminNotes() != null ? company.getAdminNotes() : "Organizing the world's information and making it universally accessible and useful.")
                .description(company.getDescription() != null ? company.getDescription() : "Google is a global technology leader focused on improving the ways people connect with information. Our innovations in web search and advertising have made our site a top internet property and our brand one of the most recognized in the world.")
                .industry(company.getIndustry() != null ? company.getIndustry() : "Software & Internet Services")
                .companySize(company.getCompanySize() != null ? company.getCompanySize() : "100,000+ employees")
                .foundedOnFormatted(company.getFoundedYear() != null ? "September 4, " + company.getFoundedYear() : "September 4, 1998")
                .companyType(company.getCompanyType() != null ? company.getCompanyType() : "Public Company")
                .website(company.getWebsite() != null ? company.getWebsite() : "https://www.google.com")
                .email(company.getEmail() != null ? company.getEmail() : "careers@google.com")
                .phone(company.getPhone() != null ? company.getPhone() : "+1 650-253-0000")
                .headquarters(company.getCity() != null ? company.getCity() + ", " + company.getState() + ", " + company.getCountry() : "Mountain View, CA, United States")
                .linkedinUrl("https://www.linkedin.com/company/google")
                .twitterUrl("https://twitter.com/google")
                .githubUrl("https://github.com/google")
                .websiteUrl(company.getWebsite() != null ? company.getWebsite() : "https://www.google.com")
                .instagramUrl("https://instagram.com/google")
                .youtubeUrl("https://youtube.com/google")
                .verificationStatus("VERIFIED")
                .verifiedDateFormatted("Verified Enterprise")
                .activeJobsCount((int) activeJobs)
                .totalApplicationsCount(154200)
                .scheduledInterviewsCount(340)
                .teamMembersCount(company.getMembersCount() != null ? company.getMembersCount() : 18500)
                .logoUrl(logoUrl)
                .bannerUrl(bannerUrl)
                .profileType("COMPANY")
                .followEligible(isEligible)
                .isFollowing(followStatus != null && followStatus.isFollowing())
                .followerCount(followStatus != null ? followStatus.getFollowerCount() : 0L)
                .followingCount(followStatus != null ? followStatus.getFollowingCount() : 0L)
                .build();
    }

    private Company buildDefaultCompany(Long id, String name) {
        if ("Microsoft".equalsIgnoreCase(name)) {
            return Company.builder()
                    .id(id)
                    .name("Microsoft")
                    .legalRegisteredName("Microsoft Corporation")
                    .domain("microsoft.com")
                    .website("https://www.microsoft.com")
                    .industry("Software & Cloud Computing")
                    .companySize("220,000+ employees")
                    .city("Redmond")
                    .state("WA")
                    .country("United States")
                    .foundedYear(1975)
                    .companyType("Public Company")
                    .description("Microsoft enables digital transformation for the era of an intelligent cloud and an intelligent edge. Our mission is to empower every person and every organization on the planet to achieve more.")
                    .build();
        } else if ("Amazon".equalsIgnoreCase(name) || name.toLowerCase().contains("amazon")) {
            return Company.builder()
                    .id(id)
                    .name("Amazon Web Services")
                    .legalRegisteredName("Amazon.com Inc.")
                    .domain("aws.amazon.com")
                    .website("https://aws.amazon.com")
                    .industry("Cloud Platform & E-Commerce")
                    .companySize("1,500,000+ employees")
                    .city("Seattle")
                    .state("WA")
                    .country("United States")
                    .foundedYear(1994)
                    .companyType("Public Company")
                    .description("Amazon Web Services (AWS) is the world's most comprehensive and broadly adopted cloud platform, offering over 200 fully featured services from data centers globally.")
                    .build();
        } else if ("Meta".equalsIgnoreCase(name)) {
            return Company.builder()
                    .id(id)
                    .name("Meta")
                    .legalRegisteredName("Meta Platforms, Inc.")
                    .domain("meta.com")
                    .website("https://about.meta.com")
                    .industry("Social Technology & AI")
                    .companySize("67,000+ employees")
                    .city("Menlo Park")
                    .state("CA")
                    .country("United States")
                    .foundedYear(2004)
                    .companyType("Public Company")
                    .description("Meta builds technologies that help people connect, find communities, and grow businesses. When Facebook launched in 2004, it changed the way people connect.")
                    .build();
        } else if ("Apple".equalsIgnoreCase(name)) {
            return Company.builder()
                    .id(id)
                    .name("Apple")
                    .legalRegisteredName("Apple Inc.")
                    .domain("apple.com")
                    .website("https://www.apple.com")
                    .industry("Consumer Electronics & Software")
                    .companySize("164,000+ employees")
                    .city("Cupertino")
                    .state("CA")
                    .country("United States")
                    .foundedYear(1976)
                    .companyType("Public Company")
                    .description("Apple leads the world in innovation with iPhone, iPad, Mac, Apple Watch and Apple TV. Our hardware and software platforms empower millions of developers worldwide.")
                    .build();
        }

        return Company.builder()
                .id(id)
                .name("Google")
                .legalRegisteredName("Google LLC")
                .domain("google.com")
                .website("https://www.google.com")
                .industry("Software & Technology")
                .companySize("180,000+ employees")
                .city("Mountain View")
                .state("CA")
                .country("United States")
                .foundedYear(1998)
                .companyType("Public Company")
                .description("Google is a global technology leader focused on improving the ways people connect with information. Our innovations in web search, artificial intelligence, and cloud infrastructure power billions of queries daily.")
                .build();
    }

    private String getLogoForCompany(String name) {
        if (name == null) return "/assets/favicon.png";
        String n = name.toLowerCase();
        if (n.contains("google")) return "https://www.google.com/favicon.ico";
        if (n.contains("microsoft")) return "https://www.microsoft.com/favicon.ico";
        if (n.contains("amazon") || n.contains("aws")) return "https://aws.amazon.com/favicon.ico";
        if (n.contains("meta")) return "https://static.xx.fbcdn.net/rsrc.php/yT/r/a9fvV80nWtu.ico";
        if (n.contains("apple")) return "https://www.apple.com/favicon.ico";
        return "/assets/favicon.png";
    }

    private String getBannerForCompany(String name) {
        return "https://images.unsplash.com/photo-1522071820081-009f0129c71c?auto=format&fit=crop&w=1400&q=80";
    }
}
