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

    @org.springframework.data.jpa.repository.Query("SELECT cg FROM UserCareerGoal cg WHERE cg.user.id IN :userIds")
    List<UserCareerGoal> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);
}
