package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.SurveyOptionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SurveyOptionRepository extends JpaRepository<SurveyOptionEntity, Long> {
    Optional<SurveyOptionEntity> findByOptionId(String optionId);
    List<SurveyOptionEntity> findByQuestion_QuestionIdOrderByDisplayOrderAsc(String questionId);
}

