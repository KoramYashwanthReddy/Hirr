package com.hyrrapp.recommendation.repository;

import com.hyrrapp.recommendation.entity.UserSavedJob;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserSavedJobRepository extends JpaRepository<UserSavedJob, Long> {

    Optional<UserSavedJob> findByUserIdAndJobId(Long userId, Long jobId);

    Page<UserSavedJob> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<UserSavedJob> findByUserId(Long userId);

    boolean existsByUserIdAndJobId(Long userId, Long jobId);

    void deleteByUserIdAndJobId(Long userId, Long jobId);
}
