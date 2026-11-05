package com.hyrrapp.modules.search.saved.repository;

import com.hyrrapp.modules.search.saved.entity.SearchAlertExecutionHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SearchAlertExecutionHistoryRepository extends JpaRepository<SearchAlertExecutionHistory, Long> {

    Optional<SearchAlertExecutionHistory> findByExecutionId(String executionId);

    Page<SearchAlertExecutionHistory> findBySavedSearchIdOrderByStartedAtDesc(Long savedSearchId, Pageable pageable);

    void deleteBySavedSearchId(Long savedSearchId);
}

