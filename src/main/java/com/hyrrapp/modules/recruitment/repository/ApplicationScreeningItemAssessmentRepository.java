package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.ApplicationScreeningItemAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ApplicationScreeningItemAssessmentRepository extends JpaRepository<ApplicationScreeningItemAssessment, Long> {

    List<ApplicationScreeningItemAssessment> findByAssessmentId(Long assessmentId);
}
