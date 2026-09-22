package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCareerGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserCareerGoalRepository extends JpaRepository<UserCareerGoal, Long> {
    List<UserCareerGoal> findByUserId(Long userId);
    boolean existsByUserIdAndGoalIgnoreCase(Long userId, String goal);
    void deleteByUserId(Long userId);
}
