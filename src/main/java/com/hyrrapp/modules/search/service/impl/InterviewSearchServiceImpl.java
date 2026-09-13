package com.hyrrapp.modules.search.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.interview.dto.InterviewResponse;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.search.criteria.InterviewSearchCriteria;
import com.hyrrapp.modules.search.service.InterviewSearchService;
import com.hyrrapp.modules.search.specification.InterviewSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewSearchServiceImpl implements InterviewSearchService {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
            "scheduledat", "scheduledAt",
            "createdat", "createdAt",
            "updatedat", "updatedAt",
            "status", "status",
            "round", "round",
            "interviewtype", "interviewType",
            "durationminutes", "durationMinutes"
    );

    private final InterviewRepository interviewRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<InterviewResponse> searchInterviews(InterviewSearchCriteria criteria, String userEmail) {
        User user = findUserByEmail(userEmail);

        if (criteria == null) {
            criteria = new InterviewSearchCriteria();
        }

        validateCriteria(criteria);

        Specification<Interview> spec = InterviewSpecification.build(user.getId(), criteria);
        Pageable pageable = buildPageable(criteria);

        Page<Interview> page = interviewRepository.findAll(spec, pageable);
        Page<InterviewResponse> responsePage = page.map(InterviewResponse::fromEntity);

        log.debug("Searched interviews for user ID {} with page {} of {}", user.getId(), page.getNumber(), page.getTotalPages());
        return PageResponse.of(responsePage);
    }

    private void validateCriteria(InterviewSearchCriteria criteria) {
        if (criteria.getPage() == null || criteria.getPage() < 0) {
            throw new BadRequestException("Page index must not be less than zero. Provided: " + criteria.getPage());
        }
        if (criteria.getSize() == null || criteria.getSize() < 1 || criteria.getSize() > 50) {
            throw new BadRequestException("Page size must be between 1 and 50. Provided: " + criteria.getSize());
        }

        if (criteria.getFromDate() != null && criteria.getToDate() != null && criteria.getFromDate().isAfter(criteria.getToDate())) {
            throw new BadRequestException("fromDate (" + criteria.getFromDate() + ") cannot be after toDate (" + criteria.getToDate() + ")");
        }

        String rawSortBy = criteria.getSortBy() != null ? criteria.getSortBy().trim().toLowerCase() : "scheduledat";
        if (!ALLOWED_SORT_FIELDS.containsKey(rawSortBy)) {
            throw new BadRequestException("Invalid sort field: '" + criteria.getSortBy() + "'. Allowed sort fields are: scheduledAt, createdAt, updatedAt, status, round, interviewType, durationMinutes");
        }

        String rawSortDir = criteria.getSortDirection() != null ? criteria.getSortDirection().trim().toLowerCase() : "asc";
        if (!rawSortDir.equals("asc") && !rawSortDir.equals("desc")) {
            throw new BadRequestException("Invalid sort direction: '" + criteria.getSortDirection() + "'. Allowed sort directions are: asc, desc");
        }
    }

    private Pageable buildPageable(InterviewSearchCriteria criteria) {
        String rawSortBy = criteria.getSortBy() != null ? criteria.getSortBy().trim().toLowerCase() : "scheduledat";
        String property = ALLOWED_SORT_FIELDS.getOrDefault(rawSortBy, "scheduledAt");

        String rawSortDir = criteria.getSortDirection() != null ? criteria.getSortDirection().trim().toLowerCase() : "asc";
        Sort.Direction direction = rawSortDir.equals("desc") ? Sort.Direction.DESC : Sort.Direction.ASC;

        return PageRequest.of(criteria.getPage(), criteria.getSize(), Sort.by(direction, property));
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }
}
