package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserTestScore;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserTestScoreRepository extends JpaRepository<UserTestScore, Long> {
    List<UserTestScore> findByUserIdOrderByIdDesc(Long userId);
}
