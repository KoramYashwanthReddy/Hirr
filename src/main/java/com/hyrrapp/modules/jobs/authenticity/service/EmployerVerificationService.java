package com.hyrrapp.modules.jobs.authenticity.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationResponseDto;
import com.hyrrapp.modules.jobs.authenticity.dto.EmployerVerificationSubmissionDto;
import com.hyrrapp.modules.jobs.authenticity.enums.EmployerVerificationStatus;
import org.springframework.data.domain.Pageable;

public interface EmployerVerificationService {

    EmployerVerificationResponseDto submitVerification(Long companyId, Long userId, EmployerVerificationSubmissionDto submission);

    EmployerVerificationResponseDto getVerificationStatus(Long companyId, Long userId);

    PageResponse<EmployerVerificationResponseDto> getVerificationQueue(EmployerVerificationStatus status, String query, Pageable pageable);

    EmployerVerificationResponseDto reviewVerification(Long requestId, EmployerVerificationStatus decision, String notes, String reviewerEmail);

    boolean isEmployerVerified(Long companyId, Long userId);
}
