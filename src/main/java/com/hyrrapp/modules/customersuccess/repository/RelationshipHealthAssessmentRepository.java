package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.RelationshipHealthAssessmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RelationshipHealthAssessmentRepository extends JpaRepository<RelationshipHealthAssessmentEntity, Long> {

    Optional<RelationshipHealthAssessmentEntity> findByAssessmentId(String assessmentId);

    List<RelationshipHealthAssessmentEntity> findByRelationshipIdOrderByAssessedAtDesc(String relationshipId);

    List<RelationshipHealthAssessmentEntity> findByCompanyIdOrderByAssessedAtDesc(Long companyId);

    Optional<RelationshipHealthAssessmentEntity> findFirstByRelationshipIdOrderByAssessedAtDesc(String relationshipId);
}

