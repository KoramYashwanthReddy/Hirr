package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserHonor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserHonorRepository extends JpaRepository<UserHonor, Long> {
    List<UserHonor> findByUserIdOrderByIdDesc(Long userId);
}
