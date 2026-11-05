package com.hyrrapp.modules.search.saved.repository;

import com.hyrrapp.modules.search.saved.entity.SearchAlertDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Set;

@Repository
public interface SearchAlertDeliveryRepository extends JpaRepository<SearchAlertDelivery, Long> {

    boolean existsBySavedSearchIdAndResultId(Long savedSearchId, String resultId);

    @Query("SELECT d.resultId FROM SearchAlertDelivery d WHERE d.savedSearchId = :savedSearchId")
    Set<String> findDeliveredResultIds(@Param("savedSearchId") Long savedSearchId);

    void deleteBySavedSearchId(Long savedSearchId);
}

