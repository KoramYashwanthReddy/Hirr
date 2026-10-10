package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserEducation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserEducationRepository extends JpaRepository<UserEducation, Long> {
    List<UserEducation> findByUserIdOrderByStartYearDesc(Long userId);
}
