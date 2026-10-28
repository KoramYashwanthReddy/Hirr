package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobCollectionItem;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobCollectionItemRepository extends JpaRepository<JobCollectionItem, Long> {

    Optional<JobCollectionItem> findByCollectionIdAndJobId(Long collectionId, Long jobId);

    boolean existsByCollectionIdAndJobId(Long collectionId, Long jobId);

    List<JobCollectionItem> findByCollectionId(Long collectionId);

    Page<JobCollectionItem> findByCollectionIdOrderByAddedAtDesc(Long collectionId, Pageable pageable);

    long countByCollectionId(Long collectionId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM JobCollectionItem i WHERE i.collectionId = :collectionId AND i.jobId = :jobId")
    int deleteByCollectionIdAndJobId(@Param("collectionId") Long collectionId, @Param("jobId") Long jobId);

    @Modifying(clearAutomatically = true)
    @Query("DELETE FROM JobCollectionItem i WHERE i.collectionId = :collectionId")
    int deleteByCollectionId(@Param("collectionId") Long collectionId);

    @Query("SELECT i.jobId FROM JobCollectionItem i WHERE i.collectionId = :collectionId ORDER BY i.addedAt DESC")
    List<Long> findJobIdsByCollectionId(@Param("collectionId") Long collectionId);
}
