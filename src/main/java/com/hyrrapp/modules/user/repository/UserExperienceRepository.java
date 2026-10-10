package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserExperience;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserExperienceRepository extends JpaRepository<UserExperience, Long> {
    List<UserExperience> findByUserIdOrderByStartYearDesc(Long userId);
}
