package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.SurveyVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyVersionRepository extends JpaRepository<SurveyVersionEntity, Long> {
    Optional<SurveyVersionEntity> findByVersionId(String versionId);
    Optional<SurveyVersionEntity> findBySurvey_SurveyIdAndVersionNumber(String surveyId, Integer versionNumber);
    List<SurveyVersionEntity> findBySurvey_SurveyIdOrderByVersionNumberDesc(String surveyId);
}

