package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCause;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserCauseRepository extends JpaRepository<UserCause, Long> {
    List<UserCause> findByUserId(Long userId);
    void deleteByUserId(Long userId);
}
