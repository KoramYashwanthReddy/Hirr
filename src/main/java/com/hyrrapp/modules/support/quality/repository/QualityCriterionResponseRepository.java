package com.hyrrapp.modules.support.quality.repository;

import com.hyrrapp.modules.support.quality.entity.QualityCriterionResponseEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface QualityCriterionResponseRepository extends JpaRepository<QualityCriterionResponseEntity, Long> {

    Optional<QualityCriterionResponseEntity> findByResponseId(String responseId);

    List<QualityCriterionResponseEntity> findByReview_ReviewId(String reviewId);

    void deleteByReview_ReviewId(String reviewId);
}

