package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserConsentHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserConsentHistoryRepository extends JpaRepository<UserConsentHistory, Long> {
    List<UserConsentHistory> findByUserIdOrderByCreatedAtDesc(Long userId);
    void deleteByUserId(Long userId);
}
