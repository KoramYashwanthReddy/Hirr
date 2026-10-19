package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCorrectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserCorrectionRequestRepository extends JpaRepository<UserCorrectionRequest, Long> {
    List<UserCorrectionRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    void deleteByUserId(Long userId);
}
