package com.hyrrapp.modules.application.specification;

import com.hyrrapp.modules.application.dto.AtsApplicationSearchCriteria;
import com.hyrrapp.modules.application.entity.JobApplication;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class AtsApplicationSpecification {

    public static Specification<JobApplication> build(Long companyId, AtsApplicationSearchCriteria criteria,
                                                       Long authorizedRecruiterId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory Tenant Isolation
            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }
            if (authorizedRecruiterId != null) {
                predicates.add(cb.equal(root.get("assignedRecruiterId"), authorizedRecruiterId));
            }

            if (criteria == null) {
                return cb.and(predicates.toArray(new Predicate[0]));
            }

            // 2. Job Filter
            if (criteria.getJobId() != null) {
                predicates.add(cb.equal(root.get("jobId"), criteria.getJobId()));
            }

            // 3. Status Filter
            if (criteria.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), criteria.getStatus()));
            }

            // 4. Recruiter Assignment Filter
            if (Boolean.TRUE.equals(criteria.getUnassignedOnly())) {
                predicates.add(cb.isNull(root.get("assignedRecruiterId")));
            } else if (criteria.getAssignedRecruiterId() != null) {
                predicates.add(cb.equal(root.get("assignedRecruiterId"), criteria.getAssignedRecruiterId()));
            }

            // 4b. Hiring Manager Assignment Filter
            if (criteria.getAssignedHiringManagerId() != null) {
                predicates.add(cb.equal(root.get("assignedHiringManagerId"), criteria.getAssignedHiringManagerId()));
            }

            // 4c. Tag Filter
            if (criteria.getTag() != null && !criteria.getTag().isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("candidateTags")), "%" + criteria.getTag().trim().toLowerCase() + "%"));
            }

            // 4d. Overdue Next Action Filter
            if (Boolean.TRUE.equals(criteria.getOverdueOnly())) {
                predicates.add(cb.and(
                        cb.isNotNull(root.get("nextActionDueAt")),
                        cb.lessThan(root.get("nextActionDueAt"), java.time.LocalDateTime.now())
                ));
            }

            // 5. Keyword Search across candidate name, candidate email, job title, and application ID
            if (criteria.getSearch() != null && !criteria.getSearch().trim().isEmpty()) {
                String term = criteria.getSearch().trim();
                String likePattern = "%" + term.toLowerCase() + "%";

                List<Predicate> searchPredicates = new ArrayList<>();
                searchPredicates.add(cb.like(cb.lower(root.get("candidateNameSnapshot")), likePattern));
                searchPredicates.add(cb.like(cb.lower(root.get("candidateEmailSnapshot")), likePattern));
                searchPredicates.add(cb.like(cb.lower(root.get("jobTitle")), likePattern));

                // If term is numeric or starts with "HIR-", check application ID
                String numericPart = term;
                if (numericPart.toUpperCase().startsWith("HIR-")) {
                    numericPart = numericPart.substring(4);
                }
                try {
                    Long appId = Long.parseLong(numericPart);
                    searchPredicates.add(cb.equal(root.get("id"), appId));
                } catch (NumberFormatException ignored) {}

                predicates.add(cb.or(searchPredicates.toArray(new Predicate[0])));
            }

            // 6. Submission Date Range (createdAt)
            if (criteria.getFromDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), criteria.getFromDate().atStartOfDay()));
            }
            if (criteria.getToDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), criteria.getToDate().atTime(LocalTime.MAX)));
            }

            // 7. Last Updated Date Range (updatedAt)
            if (criteria.getUpdatedFromDate() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("updatedAt"), criteria.getUpdatedFromDate().atStartOfDay()));
            }
            if (criteria.getUpdatedToDate() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("updatedAt"), criteria.getUpdatedToDate().atTime(LocalTime.MAX)));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}

