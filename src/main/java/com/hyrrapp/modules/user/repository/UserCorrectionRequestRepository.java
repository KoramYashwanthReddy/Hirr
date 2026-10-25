package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserCorrectionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserCorrectionRequestRepository extends JpaRepository<UserCorrectionRequest, Long> {
    List<UserCorrectionRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    long countByStatus(com.hyrrapp.modules.user.entity.CorrectionRequestStatus status);
    org.springframework.data.domain.Page<UserCorrectionRequest> findByStatus(com.hyrrapp.modules.user.entity.CorrectionRequestStatus status, org.springframework.data.domain.Pageable pageable);
    void deleteByUserId(Long userId);
}
