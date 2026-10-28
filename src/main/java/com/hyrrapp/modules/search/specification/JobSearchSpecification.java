package com.hyrrapp.modules.search.specification;

import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Dynamic JPA criteria specification builder for Job Search, Discovery, and Multi-Facet Filtering.
 */
public class JobSearchSpecification {

    public static Specification<JobPosting> build(JobSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            LocalDateTime now = LocalDateTime.now();

            // 1. Publication status & lifecycle boundary (strict candidate discoverability)
            if (criteria.getStatus() == null || criteria.getStatus().isBlank() || "ACTIVE".equalsIgnoreCase(criteria.getStatus()) || "PUBLISHED".equalsIgnoreCase(criteria.getStatus())) {
                Predicate activeOrPublished = cb.or(
                        cb.equal(cb.upper(root.get("status")), "ACTIVE"),
                        cb.equal(cb.upper(root.get("status")), "PUBLISHED"),
                        cb.isNull(root.get("status"))
                );
                Predicate notExpired = cb.or(
                        cb.isNull(root.get("expiresAt")),
                        cb.greaterThan(root.get("expiresAt"), now)
                );
                Predicate publishedReached = cb.or(
                        cb.isNull(root.get("scheduledPublishAt")),
                        cb.lessThanOrEqualTo(root.get("scheduledPublishAt"), now)
                );
                Predicate approved = cb.or(
                        cb.isNull(root.get("approvalStatus")),
                        cb.equal(cb.upper(root.get("approvalStatus")), "APPROVED")
                );

                predicates.add(cb.and(activeOrPublished, notExpired, publishedReached, approved));
            } else if (!"ALL".equalsIgnoreCase(criteria.getStatus())) {
                predicates.add(cb.equal(cb.upper(root.get("status")), criteria.getStatus().toUpperCase()));
            }

            // 2. Company tenant isolation (if specified)
            if (criteria.getCompanyId() != null) {
                predicates.add(cb.equal(root.get("companyId"), criteria.getCompanyId()));
            }

            // 3. Multi-token free-text search across Title, Description, Responsibilities, Skills, Company, Location, Department
            if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
                String normalized = criteria.getQuery().trim().toLowerCase();
                String[] tokens = normalized.split("\\s+");

                for (String token : tokens) {
                    if (token.isBlank()) continue;
                    String pattern = "%" + token + "%";

                    Predicate titleMatch = cb.like(cb.lower(cb.coalesce(root.get("title"), "")), pattern);
                    Predicate companyMatch = cb.like(cb.lower(cb.coalesce(root.get("company"), "")), pattern);
                    Predicate skillsMatch = cb.like(cb.lower(cb.coalesce(root.get("skills"), "")), pattern);
                    Predicate reqSkillsMatch = cb.like(cb.lower(cb.coalesce(root.get("requiredSkills"), "")), pattern);
                    Predicate prefSkillsMatch = cb.like(cb.lower(cb.coalesce(root.get("preferredSkills"), "")), pattern);
                    Predicate locationMatch = cb.like(cb.lower(cb.coalesce(root.get("location"), "")), pattern);
                    Predicate deptMatch = cb.like(cb.lower(cb.coalesce(root.get("department"), "")), pattern);
                    Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);
                    Predicate respMatch = cb.like(cb.lower(cb.coalesce(root.get("responsibilities"), "")), pattern);

                    predicates.add(cb.or(titleMatch, companyMatch, skillsMatch, reqSkillsMatch, prefSkillsMatch, locationMatch, deptMatch, descMatch, respMatch));
                }
            }

            // 4. Location filter (free-text or locationId)
            if (criteria.getLocationId() != null) {
                predicates.add(cb.equal(root.get("locationId"), criteria.getLocationId()));
            } else if (criteria.getLocation() != null && !criteria.getLocation().isBlank()) {
                String locPattern = "%" + criteria.getLocation().trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("location"), "")), locPattern));
            }

            // 5. Category ID filter
            if (criteria.getCategoryId() != null) {
                predicates.add(cb.equal(root.get("categoryId"), criteria.getCategoryId()));
            }

            // 6. Workplace arrangement (Remote, Hybrid, On-site)
            List<String> workplaces = new ArrayList<>();
            if (criteria.getWorkplace() != null && !criteria.getWorkplace().isEmpty()) {
                workplaces.addAll(criteria.getWorkplace());
            } else if (criteria.getWorkMode() != null && !criteria.getWorkMode().isBlank() && !"ALL".equalsIgnoreCase(criteria.getWorkMode())) {
                workplaces.add(criteria.getWorkMode());
            }

            if (!workplaces.isEmpty()) {
                List<Predicate> workplacePreds = new ArrayList<>();
                for (String wp : workplaces) {
                    String normWp = wp.trim().toLowerCase();
                    if (normWp.contains("remote")) {
                        workplacePreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("workMode"), "")), "%remote%"),
                                cb.like(cb.lower(cb.coalesce(root.get("location"), "")), "%remote%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%remote%")
                        ));
                    } else if (normWp.contains("hybrid")) {
                        workplacePreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("workMode"), "")), "%hybrid%"),
                                cb.like(cb.lower(cb.coalesce(root.get("location"), "")), "%hybrid%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%hybrid%")
                        ));
                    } else if (normWp.contains("on-site") || normWp.contains("onsite")) {
                        workplacePreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("workMode"), "")), "%on-site%"),
                                cb.like(cb.lower(cb.coalesce(root.get("workMode"), "")), "%onsite%"),
                                cb.and(
                                        cb.notLike(cb.lower(cb.coalesce(root.get("location"), "")), "%remote%"),
                                        cb.notLike(cb.lower(cb.coalesce(root.get("location"), "")), "%hybrid%")
                                )
                        ));
                    }
                }
                if (!workplacePreds.isEmpty()) {
                    predicates.add(cb.or(workplacePreds.toArray(new Predicate[0])));
                }
            }

            // 7. Employment type
            List<String> empTypes = new ArrayList<>();
            if (criteria.getEmploymentTypes() != null && !criteria.getEmploymentTypes().isEmpty()) {
                empTypes.addAll(criteria.getEmploymentTypes());
            } else if (criteria.getEmploymentType() != null && !criteria.getEmploymentType().isBlank() && !"ALL".equalsIgnoreCase(criteria.getEmploymentType())) {
                empTypes.add(criteria.getEmploymentType());
            }

            if (!empTypes.isEmpty()) {
                List<Predicate> empPreds = new ArrayList<>();
                for (String et : empTypes) {
                    empPreds.add(cb.like(cb.lower(cb.coalesce(root.get("employmentType"), "")), "%" + et.trim().toLowerCase() + "%"));
                }
                predicates.add(cb.or(empPreds.toArray(new Predicate[0])));
            }

            // 8. Experience level & numeric range
            List<String> expLevels = new ArrayList<>();
            if (criteria.getExperienceLevels() != null && !criteria.getExperienceLevels().isEmpty()) {
                expLevels.addAll(criteria.getExperienceLevels());
            } else if (criteria.getExperienceLevel() != null && !criteria.getExperienceLevel().isBlank() && !"ALL".equalsIgnoreCase(criteria.getExperienceLevel())) {
                expLevels.add(criteria.getExperienceLevel());
            }

            if (!expLevels.isEmpty()) {
                List<Predicate> expPreds = new ArrayList<>();
                for (String el : expLevels) {
                    String normEl = el.trim().toLowerCase();
                    if (normEl.contains("entry") || normEl.contains("junior") || normEl.contains("associate")) {
                        expPreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%entry%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%entry%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%junior%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%intern%")
                        ));
                    } else if (normEl.contains("lead") || normEl.contains("staff") || normEl.contains("principal") || normEl.contains("architect")) {
                        expPreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%lead%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%lead%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%staff%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%principal%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%architect%")
                        ));
                    } else if (normEl.contains("director") || normEl.contains("head") || normEl.contains("vp") || normEl.contains("executive")) {
                        expPreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%director%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%director%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%head%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%vp%")
                        ));
                    } else {
                        expPreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%mid%"),
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%senior%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%senior%")
                        ));
                    }
                }
                predicates.add(cb.or(expPreds.toArray(new Predicate[0])));
            }

            if (criteria.getMinExperience() != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("maxExperienceYears")),
                        cb.greaterThanOrEqualTo(root.get("maxExperienceYears"), criteria.getMinExperience())
                ));
            }
            if (criteria.getMaxExperience() != null) {
                predicates.add(cb.or(
                        cb.isNull(root.get("minExperienceYears")),
                        cb.lessThanOrEqualTo(root.get("minExperienceYears"), criteria.getMaxExperience())
                ));
            }

            // 9. Department filter
            if (criteria.getDepartment() != null && !criteria.getDepartment().isBlank() && !"ALL".equalsIgnoreCase(criteria.getDepartment())) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("department"), "")), "%" + criteria.getDepartment().trim().toLowerCase() + "%"));
            }

            // 10. Specific company name
            if (criteria.getCompany() != null && !criteria.getCompany().isBlank() && !"ALL".equalsIgnoreCase(criteria.getCompany())) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("company"), "")), "%" + criteria.getCompany().trim().toLowerCase() + "%"));
            }

            // 11. Skills filter (matches across skills, requiredSkills, preferredSkills)
            if (criteria.getSkills() != null && !criteria.getSkills().isEmpty()) {
                for (String sk : criteria.getSkills()) {
                    if (sk == null || sk.isBlank()) continue;
                    String pattern = "%" + sk.trim().toLowerCase() + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(cb.coalesce(root.get("skills"), "")), pattern),
                            cb.like(cb.lower(cb.coalesce(root.get("requiredSkills"), "")), pattern),
                            cb.like(cb.lower(cb.coalesce(root.get("preferredSkills"), "")), pattern)
                    ));
                }
            }

            // 12. Salary / Compensation range
            Integer sMin = criteria.getEffectiveSalaryMin();
            Integer sMax = criteria.getEffectiveSalaryMax();
            if (sMin != null && sMin > 0) {
                BigDecimal minBd = new BigDecimal(sMin);
                predicates.add(cb.or(
                        cb.and(cb.isNotNull(root.get("salaryMax")), cb.greaterThanOrEqualTo(root.get("salaryMax"), minBd)),
                        cb.and(cb.isNotNull(root.get("salaryMin")), cb.greaterThanOrEqualTo(root.get("salaryMin"), minBd))
                ));
            }
            if (sMax != null && sMax > 0) {
                BigDecimal maxBd = new BigDecimal(sMax);
                predicates.add(cb.or(
                        cb.and(cb.isNotNull(root.get("salaryMin")), cb.lessThanOrEqualTo(root.get("salaryMin"), maxBd)),
                        cb.and(cb.isNotNull(root.get("salaryMax")), cb.lessThanOrEqualTo(root.get("salaryMax"), maxBd))
                ));
            }

            if (criteria.getCurrency() != null && !criteria.getCurrency().isBlank()) {
                predicates.add(cb.or(
                        cb.isNull(root.get("currency")),
                        cb.equal(cb.upper(root.get("currency")), criteria.getCurrency().trim().toUpperCase())
                ));
            }

            if (criteria.getPayPeriod() != null && !criteria.getPayPeriod().isBlank()) {
                predicates.add(cb.or(
                        cb.isNull(root.get("payPeriod")),
                        cb.equal(cb.upper(root.get("payPeriod")), criteria.getPayPeriod().trim().toUpperCase())
                ));
            }

            // 13. Education level
            if (criteria.getEducationLevel() != null && !criteria.getEducationLevel().isBlank()) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("educationRequirement"), "")), "%" + criteria.getEducationLevel().trim().toLowerCase() + "%"));
            }

            // 14. Recency filter (posted within X days)
            if (criteria.getPostedWithin() != null && criteria.getPostedWithin() > 0) {
                LocalDateTime cutoff = now.minusDays(criteria.getPostedWithin());
                predicates.add(cb.greaterThanOrEqualTo(cb.coalesce(root.get("publishedAt"), root.get("createdAt")), cutoff));
            }

            // 15. Early applicant filter
            if (Boolean.TRUE.equals(criteria.getUnder10Applicants())) {
                predicates.add(cb.lessThan(cb.coalesce(root.get("applicationsCount"), 0), 10));
            }

            // 16. Featured / promoted listings filter
            if (Boolean.TRUE.equals(criteria.getIsFeatured())) {
                predicates.add(cb.isTrue(root.get("isFeatured")));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
