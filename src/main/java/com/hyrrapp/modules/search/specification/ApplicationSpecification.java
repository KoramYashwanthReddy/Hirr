package com.hyrrapp.modules.search.specification;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.search.criteria.ApplicationSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class ApplicationSpecification {

    public static Specification<JobApplication> build(Long userId, ApplicationSearchCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory ownership restriction
            predicates.add(criteriaBuilder.equal(root.get("user").get("id"), userId));

            if (criteria == null) {
                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }

            // 2. Keyword search across companyName, jobTitle, location, notes
            if (criteria.getKeyword() != null && !criteria.getKeyword().isBlank()) {
                String kw = "%" + criteria.getKeyword().trim().toLowerCase() + "%";
                Predicate companyMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("companyName")), kw);
                Predicate titleMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("jobTitle")), kw);
                Predicate locationMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("location")), kw);
                Predicate notesMatch = criteriaBuilder.like(criteriaBuilder.lower(root.get("notes")), kw);
                predicates.add(criteriaBuilder.or(companyMatch, titleMatch, locationMatch, notesMatch));
            }

            // 3. Company name filter
            if (criteria.getCompany() != null && !criteria.getCompany().isBlank()) {
                String company = "%" + criteria.getCompany().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.like(criteriaBuilder.lower(root.get("companyName")), company));
            }

            // 4. Job title filter
            if (criteria.getJobTitle() != null && !criteria.getJobTitle().isBlank()) {
                String title = "%" + criteria.getJobTitle().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.like(criteriaBuilder.lower(root.get("jobTitle")), title));
            }

            // 5. Location filter
            if (criteria.getLocation() != null && !criteria.getLocation().isBlank()) {
                String loc = "%" + criteria.getLocation().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.like(criteriaBuilder.lower(root.get("location")), loc));
            }

            // 6. Application status filter
            if (criteria.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), criteria.getStatus()));
            }

            // 7. Employment type filter
            if (criteria.getEmploymentType() != null) {
                predicates.add(criteriaBuilder.equal(root.get("employmentType"), criteria.getEmploymentType()));
            }

            // 8. Date range filters on appliedDate
            if (criteria.getFromDate() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("appliedDate"), criteria.getFromDate()));
            }
            if (criteria.getToDate() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("appliedDate"), criteria.getToDate()));
            }

            // 9. Salary range filters
            if (criteria.getMinSalary() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("salary"), criteria.getMinSalary()));
            }
            if (criteria.getMaxSalary() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("salary"), criteria.getMaxSalary()));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
