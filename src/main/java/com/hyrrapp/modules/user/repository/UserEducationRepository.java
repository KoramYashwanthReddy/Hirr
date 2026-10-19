package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserEducation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserEducationRepository extends JpaRepository<UserEducation, Long> {
    List<UserEducation> findByUserIdOrderByStartYearDesc(Long userId);
    java.util.Optional<UserEducation> findByIdAndUserId(Long id, Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT ue FROM UserEducation ue WHERE ue.user.id IN :userIds ORDER BY ue.startYear DESC")
    List<UserEducation> findByUserIdIn(@org.springframework.data.repository.query.Param("userIds") java.util.Collection<Long> userIds);
}
