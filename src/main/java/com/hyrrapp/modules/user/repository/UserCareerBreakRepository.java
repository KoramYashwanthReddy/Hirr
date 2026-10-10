package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCareerBreak;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserCareerBreakRepository extends JpaRepository<UserCareerBreak, Long> {
    List<UserCareerBreak> findByUserIdOrderByIdDesc(Long userId);
}
