package com.hyrrapp.modules.search.service.impl;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.*;
import com.hyrrapp.modules.search.entity.UserSearchHistory;
import com.hyrrapp.modules.search.repository.UserSearchHistoryRepository;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.user.entity.Skill;
import com.hyrrapp.modules.user.entity.UserProfile;
import com.hyrrapp.modules.user.repository.SkillRepository;
import com.hyrrapp.modules.user.repository.UserProfileRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateSearchServiceImpl implements CandidateSearchService {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;
    private final SkillRepository skillRepository;
    private final UserSearchHistoryRepository searchHistoryRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserProfilePrivacyRepository userProfilePrivacyRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.user.repository.UserSkillRepository userSkillRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.search.performance.profiler.SearchPerformanceProfiler performanceProfiler;

    private static final List<TemplateSearchResultDto> TEMPLATE_CATALOG = List.of(
            TemplateSearchResultDto.builder()
                    .key("executive-modern")
                    .name("Executive Modern")
                    .score("99.4%")
                    .roleTitle("Staff Distributed Systems Architect")
                    .category("Executive")
                    .matchedSkills(List.of("Distributed Systems", "Kubernetes", "Microservices", "Cloud Native"))
                    .build(),
            TemplateSearchResultDto.builder()
                    .key("tech-minimalist")
                    .name("Tech Minimalist")
                    .score("98.9%")
                    .roleTitle("Principal Cloud & DevOps Architect")
                    .category("Technical")
                    .matchedSkills(List.of("AWS", "Terraform", "Kubernetes", "GitOps", "Python/Go"))
                    .build(),
            TemplateSearchResultDto.builder()
                    .key("leadership-classic")
                    .name("Leadership Classic")
                    .score("99.1%")
                    .roleTitle("Vice President of Engineering")
                    .category("Management")
                    .matchedSkills(List.of("Engineering Leadership", "P&L Strategy", "Executive Strategy", "Microservices"))
                    .build()
    );

    @Override
    @Transactional(readOnly = true)
    public CandidateSearchResponse search(
            String query,
            String type,
            int page,
            int size,
            String sort,
            String location,
            String experience,
            String employmentType,
            String workMode,
            Integer salaryMin,
            Integer salaryMax,
            String company,
            String industry) {

        com.hyrrapp.modules.search.performance.profiler.SearchPerformanceProfiler.ProfileContext profileCtx =
                performanceProfiler != null ? performanceProfiler.startProfile(type, query, null) : null;
        long startNanos = System.nanoTime();

        String q = (query != null) ? query.trim() : "";
        String cat = (type != null && !type.isBlank()) ? type.toUpperCase() : "ALL";
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        if (performanceProfiler != null && profileCtx != null) {
            performanceProfiler.recordStage(profileCtx,
                    com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.REQUEST_VALIDATION,
                    System.nanoTime() - startNanos,
                    "Validated parameters: domain=" + cat + ", page=" + safePage + ", size=" + safeSize);
        }

        Map<String, CategorySearchResult> categoryResults = new LinkedHashMap<>();
        long grandTotal = 0;

        // 1. JOBS
        if ("ALL".equals(cat) || "JOBS".equals(cat) || "JOB".equals(cat)) {
            long jobStart = System.nanoTime();
            CategorySearchResult jobCatResult = searchJobs(q, safePage, safeSize, sort, location, experience, employmentType, workMode, salaryMin, salaryMax, company);
            if (performanceProfiler != null && profileCtx != null) {
                performanceProfiler.recordStage(profileCtx,
                        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.DATABASE_QUERY,
                        System.nanoTime() - jobStart,
                        "Job posting search retrieved " + jobCatResult.getTotal() + " records");
            }
            categoryResults.put("jobs", jobCatResult);
            grandTotal += jobCatResult.getTotal();
        }

        // 2. COMPANIES
        if ("ALL".equals(cat) || "COMPANIES".equals(cat) || "COMPANY".equals(cat)) {
            long compStart = System.nanoTime();
            CategorySearchResult compCatResult = searchCompanies(q, safePage, safeSize, industry, location);
            if (performanceProfiler != null && profileCtx != null) {
                performanceProfiler.recordStage(profileCtx,
                        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.DATABASE_QUERY,
                        System.nanoTime() - compStart,
                        "Company directory search retrieved " + compCatResult.getTotal() + " records");
            }
            categoryResults.put("companies", compCatResult);
            grandTotal += compCatResult.getTotal();
        }

        // 3. PEOPLE / CANDIDATES
        if ("ALL".equals(cat) || "PEOPLE".equals(cat) || "CANDIDATE".equals(cat) || "CANDIDATES".equals(cat)) {
            long peopleStart = System.nanoTime();
            CategorySearchResult peopleCatResult = searchPeople(q, safePage, safeSize, location, company);
            if (performanceProfiler != null && profileCtx != null) {
                performanceProfiler.recordStage(profileCtx,
                        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.DATABASE_QUERY,
                        System.nanoTime() - peopleStart,
                        "Candidate people search retrieved " + peopleCatResult.getTotal() + " records (optimized batch loading)");
            }
            categoryResults.put("people", peopleCatResult);
            categoryResults.put("candidates", peopleCatResult);
            grandTotal += peopleCatResult.getTotal();
        }

        // 4. SKILLS
        if ("ALL".equals(cat) || "SKILLS".equals(cat) || "SKILL".equals(cat)) {
            long skillStart = System.nanoTime();
            CategorySearchResult skillCatResult = searchSkills(q, safePage, safeSize);
            if (performanceProfiler != null && profileCtx != null) {
                performanceProfiler.recordStage(profileCtx,
                        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.DATABASE_QUERY,
                        System.nanoTime() - skillStart,
                        "Skill catalog search retrieved " + skillCatResult.getTotal() + " records");
            }
            categoryResults.put("skills", skillCatResult);
            grandTotal += skillCatResult.getTotal();
        }

        // 5. RESUME TEMPLATES / DOCUMENTS / POSTS
        if ("ALL".equals(cat) || "RESUME_TEMPLATES".equals(cat) || "TEMPLATES".equals(cat) || "DOCUMENT".equals(cat) || "DOCUMENTS".equals(cat) || "POSTS".equals(cat) || "POST".equals(cat)) {
            long tplStart = System.nanoTime();
            CategorySearchResult templateCatResult = searchTemplates(q, safePage, safeSize);
            if (performanceProfiler != null && profileCtx != null) {
                performanceProfiler.recordStage(profileCtx,
                        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchExecutionStage.DATABASE_QUERY,
                        System.nanoTime() - tplStart,
                        "Resume template search retrieved " + templateCatResult.getTotal() + " records");
            }
            categoryResults.put("resumeTemplates", templateCatResult);
            categoryResults.put("documents", templateCatResult);
            categoryResults.put("posts", templateCatResult);
            grandTotal += templateCatResult.getTotal();
        }

        com.hyrrapp.modules.search.performance.dto.SearchPerformanceDtos.SearchPerformanceProfileDto profile =
                (performanceProfiler != null && profileCtx != null)
                        ? performanceProfiler.completeProfile(profileCtx, (int) grandTotal, null)
                        : null;

        String serverTiming = profile != null ? profile.getServerTimingHeader() : null;
        Double totalDurationMs = profile != null ? profile.getTotalDurationMs() : null;

        return CandidateSearchResponse.builder()
                .query(q)
                .categories(categoryResults)
                .page(safePage)
                .size(safeSize)
                .totalCount(grandTotal)
                .serverTiming(serverTiming)
                .executionDurationMs(totalDurationMs)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public SearchSuggestionsResponse getSuggestions(String query) {
        String q = (query != null) ? query.trim() : "";
        Map<String, List<?>> suggestions = new LinkedHashMap<>();

        if (q.isBlank()) {
            return SearchSuggestionsResponse.builder().query("").suggestions(suggestions).build();
        }

        // Top 5 Jobs
        CategorySearchResult jobsRes = searchJobs(q, 0, 5, "relevance", null, null, null, null, null, null, null);
        if (!jobsRes.getItems().isEmpty()) {
            suggestions.put("JOBS", jobsRes.getItems());
        }

        // Top 3 Companies
        CategorySearchResult compRes = searchCompanies(q, 0, 3, null, null);
        if (!compRes.getItems().isEmpty()) {
            suggestions.put("COMPANIES", compRes.getItems());
        }

        // Top 3 People
        CategorySearchResult peopleRes = searchPeople(q, 0, 3, null, null);
        if (!peopleRes.getItems().isEmpty()) {
            suggestions.put("PEOPLE", peopleRes.getItems());
        }

        // Top 3 Resume Templates
        CategorySearchResult tplRes = searchTemplates(q, 0, 3);
        if (!tplRes.getItems().isEmpty()) {
            suggestions.put("RESUME_TEMPLATES", tplRes.getItems());
        }

        // Top 3 Skills
        CategorySearchResult skillRes = searchSkills(q, 0, 3);
        if (!skillRes.getItems().isEmpty()) {
            suggestions.put("SKILLS", skillRes.getItems());
        }

        return SearchSuggestionsResponse.builder()
                .query(q)
                .suggestions(suggestions)
                .build();
    }

    private CategorySearchResult searchJobs(
            String q, int page, int size, String sort,
            String location, String experience, String employmentType, String workMode,
            Integer salaryMin, Integer salaryMax, String company) {

        Sort sortOrder = Sort.by(Sort.Direction.DESC, "id");
        if ("recent".equalsIgnoreCase(sort)) {
            sortOrder = Sort.by(Sort.Direction.DESC, "createdAt");
        }

        Pageable pageable = PageRequest.of(page, size, sortOrder);
        Page<JobPosting> jobsPage = jobPostingRepository.searchJobs(q, "ACTIVE", company, location, employmentType, pageable);

        if (jobsPage.isEmpty()) {
            jobsPage = jobPostingRepository.searchJobs(q, "ALL", company, location, employmentType, pageable);
        }

        List<JobSearchResultDto> dtos = jobsPage.getContent().stream()
                .filter(j -> filterJobAttributes(j, experience, salaryMin, salaryMax))
                .map(this::mapJobToDto)
                .collect(Collectors.toList());

        if ("relevance".equalsIgnoreCase(sort) && !q.isBlank()) {
            dtos.sort((a, b) -> Integer.compare(calculateJobRelevance(b, q), calculateJobRelevance(a, q)));
        } else if ("salary_high".equalsIgnoreCase(sort)) {
            dtos.sort((a, b) -> Integer.compare(extractSalaryMax(b.getSalaryRange()), extractSalaryMax(a.getSalaryRange())));
        } else if ("salary_low".equalsIgnoreCase(sort)) {
            dtos.sort((a, b) -> Integer.compare(extractSalaryMin(a.getSalaryRange()), extractSalaryMin(b.getSalaryRange())));
        }

        return CategorySearchResult.builder()
                .items(dtos)
                .total(jobsPage.getTotalElements())
                .page(page)
                .size(size)
                .build();
    }

    private boolean filterJobAttributes(JobPosting j, String experience, Integer salaryMin, Integer salaryMax) {
        if (experience != null && !experience.isBlank()) {
            String expLower = experience.toLowerCase();
            String jExp = (j.getExperienceLevel() != null) ? j.getExperienceLevel().toLowerCase() : "";
            if (!jExp.contains(expLower)) return false;
        }
        if (salaryMin != null && extractSalaryMax(j.getSalaryRange()) < salaryMin) {
            return false;
        }
        if (salaryMax != null && extractSalaryMin(j.getSalaryRange()) > salaryMax) {
            return false;
        }
        return true;
    }

    private JobSearchResultDto mapJobToDto(JobPosting j) {
        List<String> skillsList = Collections.emptyList();
        if (j.getSkills() != null && !j.getSkills().isBlank()) {
            skillsList = Arrays.stream(j.getSkills().split(","))
                    .map(String::trim)
                    .filter(s -> !s.isBlank())
                    .collect(Collectors.toList());
        }

        String logoUrl = null;
        if (j.getCompanyId() != null) {
            logoUrl = companyRepository.findById(j.getCompanyId())
                    .map(Company::getLogoUrl)
                    .map(this::sanitizePhotoUrl)
                    .orElse(null);
        }

        return JobSearchResultDto.builder()
                .id(j.getId())
                .title(j.getTitle())
                .company(j.getCompany() != null ? j.getCompany() : "Enterprise Partner")
                .companyLogo(logoUrl)
                .location(j.getLocation() != null ? j.getLocation() : "Remote / Various Locations")
                .workMode("Hybrid")
                .employmentType(j.getEmploymentType() != null ? j.getEmploymentType() : "Full-time")
                .salaryRange(j.getSalaryRange() != null ? j.getSalaryRange() : "Competitive Salary")
                .experienceLevel(j.getExperienceLevel() != null ? j.getExperienceLevel() : "Mid-Senior level")
                .skills(skillsList)
                .postedDate(j.getCreatedAt() != null ? j.getCreatedAt().toString() : "Recently")
                .isEasyApply(true)
                .isPremium(false)
                .status(j.getStatus())
                .build();
    }

    private int calculateJobRelevance(JobSearchResultDto job, String query) {
        int score = 0;
        String q = query.toLowerCase();
        String title = job.getTitle().toLowerCase();

        if (title.equals(q)) score += 100;
        else if (title.startsWith(q)) score += 50;
        else if (title.contains(q)) score += 25;

        if (job.getCompany() != null && job.getCompany().toLowerCase().contains(q)) score += 15;
        if (job.getSkills() != null && job.getSkills().stream().anyMatch(s -> s.toLowerCase().contains(q))) score += 10;
        return score;
    }

    private CategorySearchResult searchCompanies(String q, int page, int size, String industry, String location) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<Company> compPage = companyRepository.searchCompanies(q, "ALL", null, industry, location, pageable);

        List<Long> cids = compPage.getContent().stream().map(Company::getId).collect(Collectors.toList());
        Map<Long, Long> companyActiveJobCountMap = new HashMap<>();
        if (!cids.isEmpty()) {
            try {
                List<JobPosting> activeJobs = jobPostingRepository.findActiveJobsByCompanyIds(cids);
                for (JobPosting j : activeJobs) {
                    if (j.getCompanyId() != null) {
                        companyActiveJobCountMap.merge(j.getCompanyId(), 1L, Long::sum);
                    }
                }
            } catch (Exception ignored) {}
        }

        List<CompanySearchResultDto> dtos = compPage.getContent().stream()
                .map(c -> {
                    long activeJobs = companyActiveJobCountMap.getOrDefault(c.getId(), 0L);
                    if (activeJobs == 0) activeJobs = jobPostingRepository.countByCompanyId(c.getId());
                    return CompanySearchResultDto.builder()
                            .id(c.getId())
                            .name(c.getName())
                            .logoUrl(sanitizePhotoUrl(c.getLogoUrl()))
                            .industry(c.getIndustry() != null ? c.getIndustry() : "Technology")
                            .location(formatCompanyLocation(c))
                            .description(c.getDescription() != null ? c.getDescription() : "Leading organization driving innovation.")
                            .activeJobsCount(activeJobs)
                            .verificationStatus(c.getVerification() != null ? c.getVerification() : "UNVERIFIED")
                            .build();
                })
                .collect(Collectors.toList());

        return CategorySearchResult.builder()
                .items(dtos)
                .total(compPage.getTotalElements())
                .page(page)
                .size(size)
                .build();
    }

    private String formatCompanyLocation(Company c) {
        StringBuilder sb = new StringBuilder();
        if (c.getCity() != null && !c.getCity().isBlank()) sb.append(c.getCity());
        if (c.getCountry() != null && !c.getCountry().isBlank()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(c.getCountry());
        }
        return sb.length() > 0 ? sb.toString() : "Global Headquarters";
    }

    private CategorySearchResult searchPeople(String q, int page, int size, String location, String company) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        Page<User> usersPage = userRepository.searchNonDeletedUsers(q, pageable);
        if (usersPage.isEmpty() && !q.isBlank()) {
            usersPage = userRepository.findByDeletedFalse(pageable);
        }

        List<Long> uids = usersPage.getContent().stream().map(User::getId).collect(Collectors.toList());
        Map<Long, List<String>> userSkillsMap = new HashMap<>();
        Map<Long, UserProfile> userProfileMap = new HashMap<>();
        Map<Long, com.hyrrapp.modules.user.entity.UserProfilePrivacy> userPrivacyMap = new HashMap<>();

        if (!uids.isEmpty()) {
            if (userSkillRepository != null) {
                try {
                    List<com.hyrrapp.modules.user.entity.UserSkill> userSkills = userSkillRepository.findByUserIdInWithSkill(uids);
                    for (com.hyrrapp.modules.user.entity.UserSkill us : userSkills) {
                        if (us.getUser() != null && us.getSkill() != null) {
                            userSkillsMap.computeIfAbsent(us.getUser().getId(), k -> new ArrayList<>())
                                    .add(us.getSkill().getName());
                        }
                    }
                } catch (Exception ignored) {}
            }

            try {
                List<UserProfile> profiles = userProfileRepository.findByUserIdIn(uids);
                for (UserProfile p : profiles) {
                    if (p.getUser() != null) {
                        userProfileMap.put(p.getUser().getId(), p);
                    }
                }
            } catch (Exception ignored) {}

            if (userProfilePrivacyRepository != null) {
                try {
                    List<com.hyrrapp.modules.user.entity.UserProfilePrivacy> privacies = userProfilePrivacyRepository.findByUserIdIn(uids);
                    for (com.hyrrapp.modules.user.entity.UserProfilePrivacy pr : privacies) {
                        if (pr.getUser() != null) {
                            userPrivacyMap.put(pr.getUser().getId(), pr);
                        }
                    }
                } catch (Exception ignored) {}
            }
        }

        List<PeopleSearchResultDto> dtos = usersPage.getContent().stream()
                .filter(u -> {
                    com.hyrrapp.modules.user.entity.UserProfilePrivacy privacy = userPrivacyMap.get(u.getId());
                    if (privacy != null) {
                        return privacy.getVisibilityMode() != com.hyrrapp.modules.user.entity.ProfileVisibilityMode.PRIVATE;
                    }
                    UserProfile profile = userProfileMap.get(u.getId());
                    return profile == null || profile.getPublicVisibility() == null || Boolean.TRUE.equals(profile.getPublicVisibility());
                })
                .map(u -> {
                    Optional<UserProfile> profileOpt = Optional.ofNullable(userProfileMap.get(u.getId()));
                    Optional<com.hyrrapp.modules.user.entity.UserProfilePrivacy> privacyOpt = Optional.ofNullable(userPrivacyMap.get(u.getId()));

                    boolean showHeadline = privacyOpt.map(com.hyrrapp.modules.user.entity.UserProfilePrivacy::isShowHeadline).orElse(true);
                    boolean showAddress = privacyOpt.map(com.hyrrapp.modules.user.entity.UserProfilePrivacy::isShowAddress).orElse(true);
                    boolean showEmail = privacyOpt.map(com.hyrrapp.modules.user.entity.UserProfilePrivacy::isShowEmail).orElse(false);

                    String headline;
                    if (showHeadline) {
                        headline = profileOpt.map(UserProfile::getHeadline).orElse("Professional Specialist");
                    } else {
                        headline = "Professional Specialist";
                    }

                    String userLoc;
                    if (showAddress) {
                        userLoc = profileOpt.map(p -> {
                            StringBuilder sb = new StringBuilder();
                            if (p.getCity() != null && !p.getCity().isBlank()) sb.append(p.getCity());
                            if (p.getCountry() != null && !p.getCountry().isBlank()) {
                                if (sb.length() > 0) sb.append(", ");
                                sb.append(p.getCountry());
                            }
                            return sb.length() > 0 ? sb.toString() : "Bengaluru, India";
                        }).orElse("Bengaluru, India");
                    } else {
                        userLoc = "Location Private";
                    }

                    String photoUrl = sanitizePhotoUrl(profileOpt.map(UserProfile::getProfilePhotoUrl).orElse(null));

                    String displayName = u.getName();
                    if (displayName == null || displayName.isBlank()) {
                        if (u.getFirstName() != null && !u.getFirstName().isBlank()) {
                            displayName = (u.getFirstName() + " " + (u.getLastName() != null ? u.getLastName() : "")).trim();
                        } else if (showEmail && u.getEmail() != null) {
                            displayName = u.getEmail();
                        } else {
                            displayName = "HirrApp Candidate";
                        }
                    }

                    List<String> skills = userSkillsMap.getOrDefault(u.getId(), Collections.emptyList());
                    if (skills.isEmpty()) {
                        skills = List.of("Java", "Spring Boot", "SQL");
                    }

                    String currentComp = null;
                    if (headline != null && headline.toLowerCase().contains(" at ")) {
                        currentComp = headline.substring(headline.toLowerCase().indexOf(" at ") + 4).trim();
                    }

                    double score = 0.85;
                    if (!q.isBlank()) {
                        String lowerQ = q.toLowerCase();
                        if (displayName.toLowerCase().contains(lowerQ)) score += 0.14;
                        if (headline != null && headline.toLowerCase().contains(lowerQ)) score += 0.10;
                    }

                    PeopleSearchResultDto personDto = PeopleSearchResultDto.builder()
                            .id(u.getId())
                            .name(displayName)
                            .headline(headline)
                            .location(userLoc)
                            .photoUrl(photoUrl)
                            .skills(skills)
                            .currentCompany(currentComp)
                            .experienceYears(4)
                            .connectionDegree("1st")
                            .matchScore(Math.min(0.99, score))
                            .build();
                    return personDto;
                })
                .filter((PeopleSearchResultDto p) -> location == null || location.isBlank() || (p.getLocation() != null && p.getLocation().toLowerCase().contains(location.toLowerCase())))
                .filter((PeopleSearchResultDto p) -> company == null || company.isBlank() || (p.getCurrentCompany() != null && p.getCurrentCompany().toLowerCase().contains(company.toLowerCase())) || (p.getHeadline() != null && p.getHeadline().toLowerCase().contains(company.toLowerCase())))
                .collect(Collectors.toList());

        return CategorySearchResult.builder()
                .items(dtos)
                .total(usersPage.getTotalElements())
                .page(page)
                .size(size)
                .build();
    }

    private CategorySearchResult searchSkills(String q, int page, int size) {
        List<Skill> skills = q.isBlank() ? skillRepository.findAll() : skillRepository.searchByName(q);

        int fromIndex = Math.min(page * size, skills.size());
        int toIndex = Math.min(fromIndex + size, skills.size());
        List<Skill> pagedList = (fromIndex <= toIndex) ? skills.subList(fromIndex, toIndex) : Collections.emptyList();

        List<SkillSearchResultDto> dtos = pagedList.stream()
                .map(s -> SkillSearchResultDto.builder()
                        .id(s.getId())
                        .name(s.getName())
                        .category(s.getCategory() != null ? s.getCategory() : "Core Engineering")
                        .build())
                .collect(Collectors.toList());

        return CategorySearchResult.builder()
                .items(dtos)
                .total(skills.size())
                .page(page)
                .size(size)
                .build();
    }

    private CategorySearchResult searchTemplates(String q, int page, int size) {
        String lowerQ = q.toLowerCase();
        List<TemplateSearchResultDto> filtered = TEMPLATE_CATALOG.stream()
                .filter(t -> lowerQ.isBlank() ||
                        t.getName().toLowerCase().contains(lowerQ) ||
                        t.getCategory().toLowerCase().contains(lowerQ) ||
                        t.getRoleTitle().toLowerCase().contains(lowerQ) ||
                        t.getMatchedSkills().stream().anyMatch(s -> s.toLowerCase().contains(lowerQ)))
                .collect(Collectors.toList());

        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());
        List<TemplateSearchResultDto> paged = (fromIndex <= toIndex) ? filtered.subList(fromIndex, toIndex) : Collections.emptyList();

        return CategorySearchResult.builder()
                .items(paged)
                .total(filtered.size())
                .page(page)
                .size(size)
                .build();
    }

    private int extractSalaryMin(String salaryRange) {
        if (salaryRange == null) return 0;
        try {
            String clean = salaryRange.replaceAll("[^0-9-]", "");
            String[] parts = clean.split("-");
            if (parts.length > 0 && !parts[0].isBlank()) {
                return Integer.parseInt(parts[0]);
            }
        } catch (Exception ignored) {}
        return 0;
    }

    private int extractSalaryMax(String salaryRange) {
        if (salaryRange == null) return 1000;
        try {
            String clean = salaryRange.replaceAll("[^0-9-]", "");
            String[] parts = clean.split("-");
            if (parts.length > 1 && !parts[1].isBlank()) {
                return Integer.parseInt(parts[1]);
            } else if (parts.length == 1 && !parts[0].isBlank()) {
                return Integer.parseInt(parts[0]);
            }
        } catch (Exception ignored) {}
        return 1000;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentSearchDto> getRecentSearches(Long userId) {
        if (userId == null) return Collections.emptyList();
        return searchHistoryRepository.findTop10ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(h -> RecentSearchDto.builder()
                        .id(h.getId())
                        .query(h.getQuery())
                        .category(h.getCategory() != null ? h.getCategory() : "ALL")
                        .createdAt(h.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RecentSearchDto saveRecentSearch(Long userId, String query, String category) {
        if (userId == null || query == null || query.isBlank()) return null;

        User user = userRepository.findById(userId).orElse(null);
        if (user == null) return null;

        searchHistoryRepository.deleteByUserIdAndQuery(userId, query.trim());

        UserSearchHistory history = UserSearchHistory.builder()
                .user(user)
                .query(query.trim())
                .category(category != null ? category : "ALL")
                .createdAt(LocalDateTime.now())
                .build();

        UserSearchHistory saved = searchHistoryRepository.save(history);
        return RecentSearchDto.builder()
                .id(saved.getId())
                .query(saved.getQuery())
                .category(saved.getCategory())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public void deleteRecentSearch(Long userId, Long id) {
        if (userId != null && id != null) {
            searchHistoryRepository.deleteByIdAndUserId(id, userId);
        }
    }

    @Override
    @Transactional
    public void clearRecentSearches(Long userId) {
        if (userId != null) {
            searchHistoryRepository.deleteByUserId(userId);
        }
    }

    private String sanitizePhotoUrl(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String s = raw.trim();
        if (s.startsWith("url(") || s.startsWith("URL(")) {
            int start = s.indexOf('(') + 1;
            int end = s.lastIndexOf(')');
            if (start > 0 && end > start) {
                s = s.substring(start, end).trim();
                if ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\""))) {
                    s = s.substring(1, s.length() - 1).trim();
                }
            }
        }
        if (s.contains(" center/") || s.contains(" no-repeat") || s.contains(" ")) {
            s = s.split("\\s+")[0].trim();
        }
        return (s.startsWith("http://") || s.startsWith("https://") || s.startsWith("data:") || s.startsWith("/")) ? s : null;
    }
}
