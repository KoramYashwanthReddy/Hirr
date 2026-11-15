package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.SurveyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyRepository extends JpaRepository<SurveyEntity, Long> {
    Optional<SurveyEntity> findBySurveyId(String surveyId);
    Optional<SurveyEntity> findByCode(String code);
    List<SurveyEntity> findByStatus(String status);
    List<SurveyEntity> findByCategoryScopeOrderByCreatedAtDesc(String categoryScope);
}

