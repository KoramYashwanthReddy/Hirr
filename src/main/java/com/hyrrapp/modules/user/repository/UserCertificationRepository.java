package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCertification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface UserCertificationRepository extends JpaRepository<UserCertification, Long> {
    List<UserCertification> findByUserIdOrderByIdDesc(Long userId);
}
