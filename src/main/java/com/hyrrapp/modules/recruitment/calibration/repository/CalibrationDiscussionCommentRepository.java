package com.hyrrapp.modules.recruitment.calibration.repository;

import com.hyrrapp.modules.recruitment.calibration.entity.CalibrationDiscussionComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CalibrationDiscussionCommentRepository extends JpaRepository<CalibrationDiscussionComment, Long> {

    List<CalibrationDiscussionComment> findByTopicIdOrderByCreatedAtAsc(Long topicId);

    long countByTopicId(Long topicId);
}
