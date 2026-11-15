package com.hyrrapp.modules.support.experience.repository;

import com.hyrrapp.modules.support.experience.entity.FeedbackQuestionResponseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FeedbackQuestionResponseRepository extends JpaRepository<FeedbackQuestionResponseEntity, Long> {
    List<FeedbackQuestionResponseEntity> findByResponse_ResponseId(String responseId);
}

