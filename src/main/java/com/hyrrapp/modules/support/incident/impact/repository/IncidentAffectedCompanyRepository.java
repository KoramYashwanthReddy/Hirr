package com.hyrrapp.modules.support.incident.impact.repository;

import com.hyrrapp.modules.support.incident.impact.entity.IncidentAffectedCompanyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IncidentAffectedCompanyRepository extends JpaRepository<IncidentAffectedCompanyEntity, Long> {

    List<IncidentAffectedCompanyEntity> findByAssessmentIdAndIsRemovedFalseOrderByCreatedAtAsc(Long assessmentId);

    List<IncidentAffectedCompanyEntity> findByAssessmentIdOrderByCreatedAtAsc(Long assessmentId);

    Optional<IncidentAffectedCompanyEntity> findByAssessmentIdAndCompanyIdAndIsRemovedFalse(Long assessmentId, Long companyId);

    long countByAssessmentIdAndIsRemovedFalse(Long assessmentId);
}

