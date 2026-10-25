package com.hyrrapp.modules.search.specification;

import com.hyrrapp.modules.search.criteria.JobSearchCriteria;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Dynamic JPA criteria specification builder for Job Search and Discovery.
 */
public class JobSearchSpecification {

    public static Specification<JobPosting> build(JobSearchCriteria criteria) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Publication status enforcement (default ACTIVE)
            if (criteria.getStatus() == null || criteria.getStatus().isBlank() || "ACTIVE".equalsIgnoreCase(criteria.getStatus())) {
                Predicate activePredicate = cb.equal(cb.upper(root.get("status")), "ACTIVE");
                Predicate nullPredicate = cb.isNull(root.get("status"));
                predicates.add(cb.or(activePredicate, nullPredicate));
            } else if (!"ALL".equalsIgnoreCase(criteria.getStatus())) {
                predicates.add(cb.equal(cb.upper(root.get("status")), criteria.getStatus().toUpperCase()));
            }

            // 2. Company tenant isolation (if specified)
            if (criteria.getCompanyId() != null) {
                predicates.add(cb.equal(root.get("companyId"), criteria.getCompanyId()));
            }

            // 3. Multi-token free-text search across Title, Skills, Company, Location, Department, Description
            if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
                String normalized = criteria.getQuery().trim().toLowerCase();
                String[] tokens = normalized.split("\\s+");

                for (String token : tokens) {
                    if (token.isBlank()) continue;
                    String pattern = "%" + token + "%";

                    Predicate titleMatch = cb.like(cb.lower(cb.coalesce(root.get("title"), "")), pattern);
                    Predicate companyMatch = cb.like(cb.lower(cb.coalesce(root.get("company"), "")), pattern);
                    Predicate skillsMatch = cb.like(cb.lower(cb.coalesce(root.get("skills"), "")), pattern);
                    Predicate locationMatch = cb.like(cb.lower(cb.coalesce(root.get("location"), "")), pattern);
                    Predicate deptMatch = cb.like(cb.lower(cb.coalesce(root.get("department"), "")), pattern);
                    Predicate descMatch = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern);

                    predicates.add(cb.or(titleMatch, companyMatch, skillsMatch, locationMatch, deptMatch, descMatch));
                }
            }

            // 4. Location filter
            if (criteria.getLocation() != null && !criteria.getLocation().isBlank()) {
                String locPattern = "%" + criteria.getLocation().trim().toLowerCase() + "%";
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("location"), "")), locPattern));
            }

            // 5. Workplace arrangement (Remote, Hybrid, On-site)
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
                                cb.like(cb.lower(cb.coalesce(root.get("location"), "")), "%remote%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%remote%")
                        ));
                    } else if (normWp.contains("hybrid")) {
                        workplacePreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("location"), "")), "%hybrid%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%hybrid%")
                        ));
                    } else if (normWp.contains("on-site") || normWp.contains("onsite")) {
                        workplacePreds.add(cb.and(
                                cb.notLike(cb.lower(cb.coalesce(root.get("location"), "")), "%remote%"),
                                cb.notLike(cb.lower(cb.coalesce(root.get("location"), "")), "%hybrid%")
                        ));
                    }
                }
                if (!workplacePreds.isEmpty()) {
                    predicates.add(cb.or(workplacePreds.toArray(new Predicate[0])));
                }
            }

            // 6. Employment type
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

            // 7. Experience level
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
                        // Mid-Senior
                        expPreds.add(cb.or(
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%mid%"),
                                cb.like(cb.lower(cb.coalesce(root.get("experienceLevel"), "")), "%senior%"),
                                cb.like(cb.lower(cb.coalesce(root.get("title"), "")), "%senior%")
                        ));
                    }
                }
                predicates.add(cb.or(expPreds.toArray(new Predicate[0])));
            }

            // 8. Department filter
            if (criteria.getDepartment() != null && !criteria.getDepartment().isBlank() && !"ALL".equalsIgnoreCase(criteria.getDepartment())) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("department"), "")), "%" + criteria.getDepartment().trim().toLowerCase() + "%"));
            }

            // 9. Specific company name
            if (criteria.getCompany() != null && !criteria.getCompany().isBlank() && !"ALL".equalsIgnoreCase(criteria.getCompany())) {
                predicates.add(cb.like(cb.lower(cb.coalesce(root.get("company"), "")), "%" + criteria.getCompany().trim().toLowerCase() + "%"));
            }

            // 10. Skills filter
            if (criteria.getSkills() != null && !criteria.getSkills().isEmpty()) {
                for (String sk : criteria.getSkills()) {
                    if (sk == null || sk.isBlank()) continue;
                    predicates.add(cb.like(cb.lower(cb.coalesce(root.get("skills"), "")), "%" + sk.trim().toLowerCase() + "%"));
                }
            }

            // 11. Recency filter (posted within X days)
            if (criteria.getPostedWithin() != null && criteria.getPostedWithin() > 0) {
                LocalDateTime cutoff = LocalDateTime.now().minusDays(criteria.getPostedWithin());
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), cutoff));
            }

            // 12. Early applicant filter
            if (Boolean.TRUE.equals(criteria.getUnder10Applicants())) {
                predicates.add(cb.lessThan(cb.coalesce(root.get("applicationsCount"), 0), 10));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
