package com.hyrrapp.search.repository;

import com.hyrrapp.search.model.RecentSearchHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RecentSearchHistoryRepository extends JpaRepository<RecentSearchHistory, Long> {

    List<RecentSearchHistory> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    void deleteByUserId(Long userId);
}
