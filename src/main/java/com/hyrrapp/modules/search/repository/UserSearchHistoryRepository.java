package com.hyrrapp.modules.search.repository;

import com.hyrrapp.modules.search.entity.UserSearchHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserSearchHistoryRepository extends JpaRepository<UserSearchHistory, Long> {
    List<UserSearchHistory> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);
    void deleteByUserId(Long userId);
    void deleteByUserIdAndQuery(Long userId, String query);
    void deleteByIdAndUserId(Long id, Long userId);
}
