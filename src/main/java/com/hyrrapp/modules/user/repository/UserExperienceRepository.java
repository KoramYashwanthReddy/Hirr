package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserExperience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserExperienceRepository extends JpaRepository<UserExperience, Long> {
    List<UserExperience> findByUserIdOrderByStartYearDesc(Long userId);
    java.util.Optional<UserExperience> findByIdAndUserId(Long id, Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT ue FROM UserExperience ue WHERE ue.user.id IN :userIds ORDER BY ue.startYear DESC")
    List<UserExperience> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);
}
