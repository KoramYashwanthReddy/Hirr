package com.hyrrapp.modules.recruitment.calibration.repository;

import com.hyrrapp.modules.recruitment.calibration.entity.CalibrationDiscussionTopic;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CalibrationDiscussionTopicRepository extends JpaRepository<CalibrationDiscussionTopic, Long> {

    List<CalibrationDiscussionTopic> findByWorkspaceIdOrderByCreatedAtAsc(Long workspaceId);

    Optional<CalibrationDiscussionTopic> findByIdAndCompanyId(Long id, Long companyId);

    long countByWorkspaceIdAndStatus(Long workspaceId, com.hyrrapp.modules.recruitment.calibration.enums.DiscussionTopicStatus status);
}
