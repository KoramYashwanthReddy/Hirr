package com.hyrrapp.modules.search.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.dto.JobApplicationResponse;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.search.criteria.ApplicationSearchCriteria;
import com.hyrrapp.modules.search.service.ApplicationSearchService;
import com.hyrrapp.modules.search.specification.ApplicationSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ApplicationSearchServiceImpl implements ApplicationSearchService {

    private static final Map<String, String> ALLOWED_SORT_FIELDS = Map.of(
            "createdat", "createdAt",
            "updatedat", "updatedAt",
            "applieddate", "appliedDate",
            "companyname", "companyName",
            "jobtitle", "jobTitle",
            "status", "status",
            "location", "location",
            "salary", "salary"
    );

    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> searchApplications(ApplicationSearchCriteria criteria, String userEmail) {
        User user = findUserByEmail(userEmail);

        if (criteria == null) {
            criteria = new ApplicationSearchCriteria();
        }

        validateCriteria(criteria);

        Specification<JobApplication> spec = ApplicationSpecification.build(user.getId(), criteria);
        Pageable pageable = buildPageable(criteria);

        Page<JobApplication> page = jobApplicationRepository.findAll(spec, pageable);
        Page<JobApplicationResponse> responsePage = page.map(JobApplicationResponse::fromEntity);

        log.debug("Searched applications for user ID {} with page {} of {}", user.getId(), page.getNumber(), page.getTotalPages());
        return PageResponse.of(responsePage);
    }

    private void validateCriteria(ApplicationSearchCriteria criteria) {
        if (criteria.getPage() == null || criteria.getPage() < 0) {
            throw new BadRequestException("Page index must not be less than zero. Provided: " + criteria.getPage());
        }
        if (criteria.getSize() == null || criteria.getSize() < 1 || criteria.getSize() > 50) {
            throw new BadRequestException("Page size must be between 1 and 50. Provided: " + criteria.getSize());
        }

        if (criteria.getFromDate() != null && criteria.getToDate() != null && criteria.getFromDate().isAfter(criteria.getToDate())) {
            throw new BadRequestException("fromDate (" + criteria.getFromDate() + ") cannot be after toDate (" + criteria.getToDate() + ")");
        }

        if (criteria.getMinSalary() != null && criteria.getMinSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("minSalary cannot be negative. Provided: " + criteria.getMinSalary());
        }
        if (criteria.getMaxSalary() != null && criteria.getMaxSalary().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("maxSalary cannot be negative. Provided: " + criteria.getMaxSalary());
        }
        if (criteria.getMinSalary() != null && criteria.getMaxSalary() != null && criteria.getMinSalary().compareTo(criteria.getMaxSalary()) > 0) {
            throw new BadRequestException("minSalary (" + criteria.getMinSalary() + ") cannot be greater than maxSalary (" + criteria.getMaxSalary() + ")");
        }

        String rawSortBy = criteria.getSortBy() != null ? criteria.getSortBy().trim().toLowerCase() : "createdat";
        if (!ALLOWED_SORT_FIELDS.containsKey(rawSortBy)) {
            throw new BadRequestException("Invalid sort field: '" + criteria.getSortBy() + "'. Allowed sort fields are: createdAt, updatedAt, appliedDate, companyName, jobTitle, status, location, salary");
        }

        String rawSortDir = criteria.getSortDirection() != null ? criteria.getSortDirection().trim().toLowerCase() : "desc";
        if (!rawSortDir.equals("asc") && !rawSortDir.equals("desc")) {
            throw new BadRequestException("Invalid sort direction: '" + criteria.getSortDirection() + "'. Allowed sort directions are: asc, desc");
        }
    }

    private Pageable buildPageable(ApplicationSearchCriteria criteria) {
        String rawSortBy = criteria.getSortBy() != null ? criteria.getSortBy().trim().toLowerCase() : "createdat";
        String property = ALLOWED_SORT_FIELDS.getOrDefault(rawSortBy, "createdAt");

        String rawSortDir = criteria.getSortDirection() != null ? criteria.getSortDirection().trim().toLowerCase() : "desc";
        Sort.Direction direction = rawSortDir.equals("asc") ? Sort.Direction.ASC : Sort.Direction.DESC;

        return PageRequest.of(criteria.getPage(), criteria.getSize(), Sort.by(direction, property));
    }

    private User findUserByEmail(String email) {
        String normalizedEmail = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalizedEmail));
    }
}
