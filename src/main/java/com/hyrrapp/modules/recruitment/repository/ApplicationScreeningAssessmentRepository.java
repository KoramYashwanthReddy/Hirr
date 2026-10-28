package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningAssessment;
import com.hyrrapp.modules.recruitment.enums.ScreeningAssessmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationScreeningAssessmentRepository extends JpaRepository<ApplicationScreeningAssessment, Long> {

    Optional<ApplicationScreeningAssessment> findByApplicationId(Long applicationId);

    List<ApplicationScreeningAssessment> findByJobId(Long jobId);

    List<ApplicationScreeningAssessment> findByCompanyId(Long companyId);

    Page<ApplicationScreeningAssessment> findByCompanyId(Long companyId, Pageable pageable);

    List<ApplicationScreeningAssessment> findByCompanyIdAndStatus(Long companyId, ScreeningAssessmentStatus status);

    Page<ApplicationScreeningAssessment> findByCompanyIdAndStatus(Long companyId, ScreeningAssessmentStatus status, Pageable pageable);

    List<ApplicationScreeningAssessment> findByReviewerId(Long reviewerId);

    Page<ApplicationScreeningAssessment> findByReviewerId(Long reviewerId, Pageable pageable);

    long countByCompanyIdAndStatus(Long companyId, ScreeningAssessmentStatus status);

    long countByCompanyId(Long companyId);
}
