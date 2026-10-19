package com.hyrrapp.modules.recommendation.repository;

import com.hyrrapp.modules.recommendation.entity.UserLearningObjective;
import com.hyrrapp.modules.recommendation.enums.LearningObjectiveStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserLearningObjectiveRepository extends JpaRepository<UserLearningObjective, Long> {

    List<UserLearningObjective> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<UserLearningObjective> findByUserIdAndStatus(Long userId, LearningObjectiveStatus status);

    Optional<UserLearningObjective> findByUserIdAndSkillNameIgnoreCaseAndTargetRoleIgnoreCase(Long userId, String skillName, String targetRole);

    long countByUserIdAndStatus(Long userId, LearningObjectiveStatus status);

    long countByUserId(Long userId);
}
