package com.hyrrapp.modules.search.specification;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.search.criteria.InterviewSearchCriteria;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

public class InterviewSpecification {

    public static Specification<Interview> build(Long userId, InterviewSearchCriteria criteria) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 1. Mandatory indirect ownership restriction (Interview -> JobApplication -> User)
            predicates.add(criteriaBuilder.equal(root.get("application").get("user").get("id"), userId));

            if (criteria == null) {
                return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
            }

            // 2. Status filter
            if (criteria.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), criteria.getStatus()));
            }

            // 3. Round filter
            if (criteria.getRound() != null) {
                predicates.add(criteriaBuilder.equal(root.get("round"), criteria.getRound()));
            }

            // 4. Interview type filter
            if (criteria.getInterviewType() != null) {
                predicates.add(criteriaBuilder.equal(root.get("interviewType"), criteria.getInterviewType()));
            }

            // 5. Date range on scheduledAt (inclusive of start and end of day)
            if (criteria.getFromDate() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("scheduledAt"), criteria.getFromDate().atStartOfDay()));
            }
            if (criteria.getToDate() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("scheduledAt"), criteria.getToDate().atTime(LocalTime.MAX)));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
