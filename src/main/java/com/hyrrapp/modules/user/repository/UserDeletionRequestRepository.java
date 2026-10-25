package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.DeletionRequestStatus;
import com.hyrrapp.modules.user.entity.UserDeletionRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserDeletionRequestRepository extends JpaRepository<UserDeletionRequest, Long> {
    List<UserDeletionRequest> findByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<UserDeletionRequest> findFirstByUserIdAndStatusInOrderByCreatedAtDesc(Long userId, Collection<DeletionRequestStatus> statuses);
    List<UserDeletionRequest> findByStatusAndGracePeriodEndsAtBefore(DeletionRequestStatus status, LocalDateTime now);
    long countByStatus(DeletionRequestStatus status);
    org.springframework.data.domain.Page<UserDeletionRequest> findByStatus(DeletionRequestStatus status, org.springframework.data.domain.Pageable pageable);
    void deleteByUserId(Long userId);
}
