package com.hyrrapp.search.engine;

import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.model.CandidateSearchProjection;
import com.hyrrapp.search.model.CompanySearchProjection;
import com.hyrrapp.search.model.JobSearchProjection;
import com.hyrrapp.search.repository.CandidateSearchProjectionRepository;
import com.hyrrapp.search.repository.CompanySearchProjectionRepository;
import com.hyrrapp.search.repository.JobSearchProjectionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class LocalProjectionSearchEngine implements SearchEngine {

    private final JobSearchProjectionRepository jobRepository;
    private final CompanySearchProjectionRepository companyRepository;
    private final CandidateSearchProjectionRepository candidateRepository;

    @Override
    public List<JobSearchResultDto> searchJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply,
            String sort,
            int page,
            int size
    ) {
        List<JobSearchProjection> allActiveJobs = jobRepository.findByStatus("ACTIVE");

        List<ScoredJob> filtered = allActiveJobs.stream()
                .filter(job -> matchesFilter(job.getLocation(), location))
                .filter(job -> matchesExact(job.getWorkMode(), workMode))
                .filter(job -> matchesExact(job.getEmploymentType(), employmentType))
                .filter(job -> matchesExact(job.getExperienceLevel(), experienceLevel))
                .filter(job -> matchesFilter(job.getDepartment(), department))
                .filter(job -> matchesSkills(job.getSkills(), skills))
                .filter(job -> matchesCompany(job, company, companyId))
                .filter(job -> matchesSalary(job, salaryMin, salaryMax))
                .filter(job -> easyApply == null || easyApply.equals(job.getEasyApply()))
                .map(job -> new ScoredJob(job, calculateJobRelevance(job, query)))
                .filter(scored -> scored.score >= 0.0)
                .collect(Collectors.toList());

        // Sort
        Comparator<ScoredJob> comparator = getJobComparator(sort);
        filtered.sort(comparator);

        // Paginate
        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());

        return filtered.subList(fromIndex, toIndex).stream()
                .map(scored -> mapJobToDto(scored.job, scored.score))
                .collect(Collectors.toList());
    }

    @Override
    public long countJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply
    ) {
        List<JobSearchProjection> allActiveJobs = jobRepository.findByStatus("ACTIVE");

        return allActiveJobs.stream()
                .filter(job -> matchesFilter(job.getLocation(), location))
                .filter(job -> matchesExact(job.getWorkMode(), workMode))
                .filter(job -> matchesExact(job.getEmploymentType(), employmentType))
                .filter(job -> matchesExact(job.getExperienceLevel(), experienceLevel))
                .filter(job -> matchesFilter(job.getDepartment(), department))
                .filter(job -> matchesSkills(job.getSkills(), skills))
                .filter(job -> matchesCompany(job, company, companyId))
                .filter(job -> matchesSalary(job, salaryMin, salaryMax))
                .filter(job -> easyApply == null || easyApply.equals(job.getEasyApply()))
                .filter(job -> calculateJobRelevance(job, query) >= 0.0)
                .count();
    }

    @Override
    public List<CompanySearchResultDto> searchCompanies(
            String query,
            String industry,
            String location,
            int page,
            int size
    ) {
        List<CompanySearchProjection> allActiveCompanies = companyRepository.findByStatus("ACTIVE");

        List<ScoredCompany> filtered = allActiveCompanies.stream()
                .filter(c -> matchesFilter(c.getIndustry(), industry))
                .filter(c -> matchesFilter(c.getLocation(), location))
                .map(c -> new ScoredCompany(c, calculateCompanyRelevance(c, query)))
                .filter(scored -> scored.score >= 0.0)
                .sorted(Comparator.comparingDouble((ScoredCompany sc) -> sc.score).reversed()
                        .thenComparing(sc -> sc.company.getId() != null ? sc.company.getId() : Long.MAX_VALUE))
                .collect(Collectors.toList());

        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());

        return filtered.subList(fromIndex, toIndex).stream()
                .map(scored -> mapCompanyToDto(scored.company, scored.score))
                .collect(Collectors.toList());
    }

    @Override
    public long countCompanies(String query, String industry, String location) {
        return companyRepository.findByStatus("ACTIVE").stream()
                .filter(c -> matchesFilter(c.getIndustry(), industry))
                .filter(c -> matchesFilter(c.getLocation(), location))
                .filter(c -> calculateCompanyRelevance(c, query) >= 0.0)
                .count();
    }

    @Override
    public List<CandidateSearchResultDto> searchCandidates(
            String query,
            String location,
            String skills,
            Integer minExperience,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        Page<CandidateSearchProjection> results = candidateRepository.findAll(
                candidateSpecification(query, location, skills, minExperience),
                PageRequest.of(safePage, safeSize));

        return results.getContent().stream()
                .map(candidate -> mapCandidateToDto(candidate, calculateCandidateRelevance(candidate, query)))
                .collect(Collectors.toList());
    }

    @Override
    public long countCandidates(String query, String location, String skills, Integer minExperience) {
        return candidateRepository.count(candidateSpecification(query, location, skills, minExperience));
    }

    private Specification<CandidateSearchProjection> candidateSpecification(
            String query, String location, String skills, Integer minExperience) {
        return (Root<CandidateSearchProjection> root, CriteriaQuery<?> criteria, CriteriaBuilder cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.isTrue(root.get("searchable")));
            predicates.add(cb.isTrue(root.get("publicProfile")));

            if (location != null && !location.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("location")), containsPattern(location), '\\'));
            }
            if (minExperience != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("experienceYears"), minExperience));
            }
            if (skills != null && !skills.isBlank()) {
                List<Predicate> skillMatches = Arrays.stream(skills.toLowerCase(Locale.ROOT).split("[,;|/\\s]+"))
                        .filter(token -> !token.isBlank())
                        .map(token -> cb.like(cb.lower(root.get("skills")), containsPattern(token), '\\'))
                        .toList();
                if (!skillMatches.isEmpty()) {
                    predicates.add(cb.or(skillMatches.toArray(Predicate[]::new)));
                }
            }

            if (query != null && !query.isBlank()) {
                String normalized = query.trim().toLowerCase(Locale.ROOT);
                String[] tokens = normalized.split("\\s+");
                List<Predicate> relevanceMatches = new ArrayList<>();
                for (String token : tokens) {
                    if (token.isBlank()) continue;
                    relevanceMatches.add(cb.like(cb.lower(root.get("fullName")), containsPattern(token), '\\'));
                    relevanceMatches.add(cb.like(cb.lower(root.get("skills")), containsPattern(token), '\\'));
                    relevanceMatches.add(cb.like(cb.lower(root.get("headline")), containsPattern(token), '\\'));
                    relevanceMatches.add(cb.like(cb.lower(root.get("currentCompany")), containsPattern(token), '\\'));
                }
                predicates.add(relevanceMatches.isEmpty()
                        ? cb.disjunction()
                        : cb.or(relevanceMatches.toArray(Predicate[]::new)));

                if (criteria.getResultType() != Long.class && criteria.getResultType() != long.class) {
                    jakarta.persistence.criteria.Expression<Integer> score = cb.literal(0);
                    score = cb.sum(score, cb.<Integer>selectCase()
                            .when(cb.like(cb.lower(root.get("fullName")), containsPattern(normalized), '\\'), 10)
                            .otherwise(0));
                    score = cb.sum(score, cb.<Integer>selectCase()
                            .when(cb.like(cb.lower(root.get("skills")), containsPattern(normalized), '\\'), 7)
                            .otherwise(0));
                    for (String token : tokens) {
                        if (token.isBlank()) continue;
                        score = cb.sum(score, cb.<Integer>selectCase()
                                .when(cb.like(cb.lower(root.get("fullName")), containsPattern(token), '\\'), 4).otherwise(0));
                        score = cb.sum(score, cb.<Integer>selectCase()
                                .when(cb.like(cb.lower(root.get("skills")), containsPattern(token), '\\'), 3).otherwise(0));
                        score = cb.sum(score, cb.<Integer>selectCase()
                                .when(cb.like(cb.lower(root.get("headline")), containsPattern(token), '\\'), 2).otherwise(0));
                        score = cb.sum(score, cb.<Integer>selectCase()
                                .when(cb.like(cb.lower(root.get("currentCompany")), containsPattern(token), '\\'), 1).otherwise(0));
                    }
                    criteria.orderBy(cb.desc(score), cb.asc(root.get("id")));
                }
            } else if (criteria.getResultType() != Long.class && criteria.getResultType() != long.class) {
                criteria.orderBy(cb.asc(root.get("id")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    private String containsPattern(String value) {
        String escaped = value.toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }

    @Override
    public FacetResponse getFacets(Long companyId) {
        List<JobSearchProjection> activeJobs = jobRepository.findByStatus("ACTIVE").stream()
                .filter(job -> companyId == null || companyId.equals(job.getCompanyId()))
                .toList();

        Map<String, Long> workModes = activeJobs.stream()
                .filter(j -> j.getWorkMode() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getWorkMode, Collectors.counting()));

        Map<String, Long> employmentTypes = activeJobs.stream()
                .filter(j -> j.getEmploymentType() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getEmploymentType, Collectors.counting()));

        Map<String, Long> experienceLevels = activeJobs.stream()
                .filter(j -> j.getExperienceLevel() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getExperienceLevel, Collectors.counting()));

        Map<String, Long> locations = activeJobs.stream()
                .filter(j -> j.getLocation() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getLocation, Collectors.counting()));

        Map<String, Long> departments = activeJobs.stream()
                .filter(j -> j.getDepartment() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getDepartment, Collectors.counting()));

        Map<String, Long> companies = activeJobs.stream()
                .filter(j -> j.getCompanyName() != null)
                .collect(Collectors.groupingBy(JobSearchProjection::getCompanyName, Collectors.counting()));

        Map<String, Long> industries = companyRepository.findByStatus("ACTIVE").stream()
                .filter(c -> c.getIndustry() != null)
                .collect(Collectors.groupingBy(CompanySearchProjection::getIndustry, Collectors.counting()));

        int minSalary = activeJobs.stream()
                .map(JobSearchProjection::getSalaryMin)
                .filter(Objects::nonNull)
                .min(Integer::compareTo)
                .orElse(0);

        int maxSalary = activeJobs.stream()
                .map(JobSearchProjection::getSalaryMax)
                .filter(Objects::nonNull)
                .max(Integer::compareTo)
                .orElse(1000000);

        return FacetResponse.builder()
                .workModes(toBuckets(workModes))
                .employmentTypes(toBuckets(employmentTypes))
                .experienceLevels(toBuckets(experienceLevels))
                .locations(toBuckets(locations))
                .departments(toBuckets(departments))
                .companies(toBuckets(companies))
                .industries(toBuckets(industries))
                .salaryRange(Map.of("min", minSalary, "max", maxSalary))
                .build();
    }

    @Override
    public SearchSuggestionsResponse getSuggestions(String query, boolean includeCandidates) {
        String q = (query != null) ? query.trim().toLowerCase() : "";
        Map<String, List<?>> suggestions = new LinkedHashMap<>();

        if (q.isBlank()) {
            return SearchSuggestionsResponse.builder().query("").suggestions(suggestions).build();
        }

        // Top 5 Job titles
        List<JobSearchResultDto> jobs = searchJobs(q, null, null, null, null, null, null, null, null, null, null, null, "RELEVANCE", 0, 5);
        if (!jobs.isEmpty()) {
            suggestions.put("JOBS", jobs);
        }

        // Top 3 Companies
        List<CompanySearchResultDto> companies = searchCompanies(q, null, null, 0, 3);
        if (!companies.isEmpty()) {
            suggestions.put("COMPANIES", companies);
        }

        // Top 3 Candidates (only if authorized)
        if (includeCandidates) {
            List<CandidateSearchResultDto> candidates = searchCandidates(q, null, null, null, 0, 3);
            if (!candidates.isEmpty()) {
                suggestions.put("PEOPLE", candidates);
            }
        }

        return SearchSuggestionsResponse.builder()
                .query(query)
                .suggestions(suggestions)
                .build();
    }

    @Override
    public void indexJob(JobSearchProjection job) {
        job.setUpdatedAt(LocalDateTime.now());
        jobRepository.save(job);
    }

    @Override
    public void deleteJob(Long jobId) {
        jobRepository.findById(jobId).ifPresent(job -> {
            job.setStatus("CLOSED");
            job.setUpdatedAt(LocalDateTime.now());
            jobRepository.save(job);
        });
    }

    @Override
    public void indexCompany(CompanySearchProjection company) {
        company.setUpdatedAt(LocalDateTime.now());
        companyRepository.save(company);
    }

    @Override
    public void deleteCompany(Long companyId) {
        companyRepository.findById(companyId).ifPresent(c -> {
            c.setStatus("INACTIVE");
            c.setUpdatedAt(LocalDateTime.now());
            companyRepository.save(c);
        });
    }

    @Override
    public void indexCandidate(CandidateSearchProjection candidate) {
        candidate.setUpdatedAt(LocalDateTime.now());
        candidateRepository.save(candidate);
    }

    @Override
    public void deleteCandidate(Long candidateId) {
        candidateRepository.findById(candidateId).ifPresent(c -> {
            c.setSearchable(false);
            c.setUpdatedAt(LocalDateTime.now());
            candidateRepository.save(c);
        });
    }

    // Helper relevance calculations
    private double calculateJobRelevance(JobSearchProjection job, String query) {
        if (query == null || query.isBlank()) {
            return 1.0;
        }
        String[] tokens = query.toLowerCase().split("\\s+");
        double score = 0.0;
        String title = (job.getTitle() != null) ? job.getTitle().toLowerCase() : "";
        String skills = (job.getSkills() != null) ? job.getSkills().toLowerCase() : "";
        String company = (job.getCompanyName() != null) ? job.getCompanyName().toLowerCase() : "";
        String desc = (job.getDescription() != null) ? job.getDescription().toLowerCase() : "";
        String dept = (job.getDepartment() != null) ? job.getDepartment().toLowerCase() : "";

        // Exact phrase matches
        String fullQuery = query.toLowerCase();
        if (title.contains(fullQuery)) score += 10.0;
        if (skills.contains(fullQuery)) score += 6.0;
        if (company.contains(fullQuery)) score += 5.0;

        // Token matches
        for (String token : tokens) {
            if (token.isBlank()) continue;
            if (title.contains(token)) score += 4.0;
            if (skills.contains(token)) score += 3.0;
            if (company.contains(token)) score += 2.0;
            if (dept.contains(token)) score += 1.5;
            if (desc.contains(token)) score += 0.5;
        }

        return score > 0 ? score : -1.0;
    }

    private double calculateCompanyRelevance(CompanySearchProjection company, String query) {
        if (query == null || query.isBlank()) {
            return 1.0;
        }
        String[] tokens = query.toLowerCase().split("\\s+");
        double score = 0.0;
        String name = (company.getName() != null) ? company.getName().toLowerCase() : "";
        String industry = (company.getIndustry() != null) ? company.getIndustry().toLowerCase() : "";
        String desc = (company.getDescription() != null) ? company.getDescription().toLowerCase() : "";

        String fullQuery = query.toLowerCase();
        if (name.contains(fullQuery)) score += 10.0;
        if (industry.contains(fullQuery)) score += 5.0;

        for (String token : tokens) {
            if (token.isBlank()) continue;
            if (name.contains(token)) score += 4.0;
            if (industry.contains(token)) score += 2.0;
            if (desc.contains(token)) score += 0.5;
        }

        return score > 0 ? score : -1.0;
    }

    private double calculateCandidateRelevance(CandidateSearchProjection candidate, String query) {
        if (query == null || query.isBlank()) {
            return 1.0;
        }
        String[] tokens = query.toLowerCase().split("\\s+");
        double score = 0.0;
        String name = (candidate.getFullName() != null) ? candidate.getFullName().toLowerCase() : "";
        String headline = (candidate.getHeadline() != null) ? candidate.getHeadline().toLowerCase() : "";
        String skills = (candidate.getSkills() != null) ? candidate.getSkills().toLowerCase() : "";
        String currentCompany = (candidate.getCurrentCompany() != null) ? candidate.getCurrentCompany().toLowerCase() : "";

        String fullQuery = query.toLowerCase();
        if (name.contains(fullQuery)) score += 10.0;
        if (skills.contains(fullQuery)) score += 7.0;

        for (String token : tokens) {
            if (token.isBlank()) continue;
            if (name.contains(token)) score += 4.0;
            if (skills.contains(token)) score += 3.0;
            if (headline.contains(token)) score += 2.0;
            if (currentCompany.contains(token)) score += 1.0;
        }

        return score > 0 ? score : -1.0;
    }

    private boolean matchesFilter(String value, String filter) {
        if (filter == null || filter.isBlank()) return true;
        if (value == null) return false;
        return value.toLowerCase().contains(filter.trim().toLowerCase());
    }

    private boolean matchesExact(String value, String filter) {
        if (filter == null || filter.isBlank()) return true;
        if (value == null) return false;
        return value.equalsIgnoreCase(filter.trim());
    }

    private boolean matchesSkills(String skillsString, String requiredSkills) {
        if (requiredSkills == null || requiredSkills.isBlank()) return true;
        if (skillsString == null) return false;
        String lowerSkills = skillsString.toLowerCase();
        String[] reqTokens = requiredSkills.toLowerCase().split("[,;|/\\s]+");
        for (String req : reqTokens) {
            if (!req.isBlank() && lowerSkills.contains(req)) {
                return true; // Match at least one requested skill
            }
        }
        return false;
    }

    private boolean matchesCompany(JobSearchProjection job, String companyName, Long companyId) {
        if (companyId != null && !companyId.equals(job.getCompanyId())) {
            return false;
        }
        if (companyName != null && !companyName.isBlank()) {
            if (job.getCompanyName() == null || !job.getCompanyName().toLowerCase().contains(companyName.trim().toLowerCase())) {
                return false;
            }
        }
        return true;
    }

    private boolean matchesSalary(JobSearchProjection job, Integer min, Integer max) {
        if (min != null && job.getSalaryMax() != null && job.getSalaryMax() < min) {
            return false;
        }
        if (max != null && job.getSalaryMin() != null && job.getSalaryMin() > max) {
            return false;
        }
        return true;
    }

    private Comparator<ScoredJob> getJobComparator(String sort) {
        Comparator<ScoredJob> tieBreaker = Comparator.comparing(
                (ScoredJob sj) -> sj.job.getId() != null ? sj.job.getId() : Long.MAX_VALUE
        );
        if ("DATE".equalsIgnoreCase(sort) || "NEWEST".equalsIgnoreCase(sort)
                || "date_desc".equalsIgnoreCase(sort) || "recent".equalsIgnoreCase(sort)
                || "createdat".equalsIgnoreCase(sort) || "updatedat".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getPostedAt() != null ? sj.job.getPostedAt() : LocalDateTime.MIN
            ).reversed().thenComparing(tieBreaker);
        } else if ("date_asc".equalsIgnoreCase(sort) || "oldest".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getPostedAt() != null ? sj.job.getPostedAt() : LocalDateTime.MAX
            ).thenComparing(tieBreaker);
        } else if ("SALARY_HIGH".equalsIgnoreCase(sort) || "salary_desc".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getSalaryMax() != null ? sj.job.getSalaryMax() : Integer.MIN_VALUE
            ).reversed().thenComparing(tieBreaker);
        } else if ("SALARY_LOW".equalsIgnoreCase(sort) || "salary_asc".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getSalaryMin() != null ? sj.job.getSalaryMin() : Integer.MAX_VALUE
            ).thenComparing(tieBreaker);
        } else if ("title_asc".equalsIgnoreCase(sort) || "name".equalsIgnoreCase(sort) || "name_asc".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getTitle() != null ? sj.job.getTitle().toLowerCase(Locale.ROOT) : "\uffff"
            ).thenComparing(tieBreaker);
        } else if ("title_desc".equalsIgnoreCase(sort) || "name_desc".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getTitle() != null ? sj.job.getTitle().toLowerCase(Locale.ROOT) : ""
            ).reversed().thenComparing(tieBreaker);
        } else if ("applicants_desc".equalsIgnoreCase(sort) || "applicantcount".equalsIgnoreCase(sort)) {
            return Comparator.comparing(
                    (ScoredJob sj) -> sj.job.getApplicantCount() != null ? sj.job.getApplicantCount() : Integer.MIN_VALUE
            ).reversed().thenComparing(tieBreaker);
        } else {
            // Default RELEVANCE with deterministic id ASC tie-breaker
            return Comparator.comparingDouble((ScoredJob sj) -> sj.score).reversed().thenComparing(tieBreaker);
        }
    }

    private List<FacetBucket> toBuckets(Map<String, Long> counts) {
        return counts.entrySet().stream()
                .map(e -> FacetBucket.builder().key(e.getKey()).label(e.getKey()).count(e.getValue()).build())
                .sorted(Comparator.comparingLong(FacetBucket::getCount).reversed())
                .collect(Collectors.toList());
    }

    private JobSearchResultDto mapJobToDto(JobSearchProjection job, double score) {
        List<String> skillsList = (job.getSkills() != null)
                ? Arrays.stream(job.getSkills().split("[,;|]")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList())
                : List.of();

        return JobSearchResultDto.builder()
                .id(job.getId())
                .title(job.getTitle())
                .companyName(job.getCompanyName())
                .companyId(job.getCompanyId())
                .location(job.getLocation())
                .workMode(job.getWorkMode())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .department(job.getDepartment())
                .skills(skillsList)
                .salaryMin(job.getSalaryMin())
                .salaryMax(job.getSalaryMax())
                .currency(job.getCurrency())
                .description(job.getDescription())
                .status(job.getStatus())
                .postedAt(job.getPostedAt())
                .easyApply(job.getEasyApply())
                .applicantCount(job.getApplicantCount())
                .score(score)
                .build();
    }

    private CompanySearchResultDto mapCompanyToDto(CompanySearchProjection c, double score) {
        return CompanySearchResultDto.builder()
                .id(c.getId())
                .name(c.getName())
                .industry(c.getIndustry())
                .location(c.getLocation())
                .description(c.getDescription())
                .website(c.getWebsite())
                .sizeRange(c.getSizeRange())
                .logoUrl(c.getLogoUrl())
                .activeJobsCount(c.getActiveJobsCount())
                .verified(c.getVerified())
                .status(c.getStatus())
                .score(score)
                .build();
    }

    private CandidateSearchResultDto mapCandidateToDto(CandidateSearchProjection c, double score) {
        List<String> skillsList = (c.getSkills() != null)
                ? Arrays.stream(c.getSkills().split("[,;|]")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList())
                : List.of();

        return CandidateSearchResultDto.builder()
                .id(c.getId())
                .userId(c.getUserId())
                .fullName(c.getFullName())
                .headline(c.getHeadline())
                .location(c.getLocation())
                .skills(skillsList)
                .experienceYears(c.getExperienceYears())
                .currentCompany(c.getCurrentCompany())
                .avatarUrl(c.getAvatarUrl())
                .score(score)
                .build();
    }

    private record ScoredJob(JobSearchProjection job, double score) {}
    private record ScoredCompany(CompanySearchProjection company, double score) {}
    private record ScoredCandidate(CandidateSearchProjection candidate, double score) {}
}
