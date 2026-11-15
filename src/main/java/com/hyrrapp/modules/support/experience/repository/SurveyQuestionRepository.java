package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.SurveyQuestionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyQuestionRepository extends JpaRepository<SurveyQuestionEntity, Long> {
    Optional<SurveyQuestionEntity> findByQuestionId(String questionId);
    List<SurveyQuestionEntity> findBySurvey_SurveyIdOrderByDisplayOrderAsc(String surveyId);
    void deleteBySurvey_SurveyId(String surveyId);
}

