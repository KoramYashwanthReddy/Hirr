package com.hyrrapp.modules.candidate.interviewprep.repository;

import com.hyrrapp.modules.candidate.interviewprep.entity.InterviewPrepResource;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceCategory;
import com.hyrrapp.modules.candidate.interviewprep.entity.PrepResourceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InterviewPrepResourceRepository extends JpaRepository<InterviewPrepResource, Long> {

    List<InterviewPrepResource> findByIsPublishedTrueOrderByIsFeaturedDescCreatedAtDesc();

    Page<InterviewPrepResource> findByIsPublishedTrue(Pageable pageable);

    Page<InterviewPrepResource> findByIsPublishedTrueAndCategory(PrepResourceCategory category, Pageable pageable);

    Page<InterviewPrepResource> findByIsPublishedTrueAndResourceType(PrepResourceType resourceType, Pageable pageable);

    @Query("SELECT r FROM InterviewPrepResource r WHERE r.isPublished = true " +
            "AND (:category IS NULL OR r.category = :category) " +
            "AND (:resourceType IS NULL OR r.resourceType = :resourceType) " +
            "AND (:search IS NULL OR LOWER(r.title) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(r.description) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<InterviewPrepResource> searchResources(@Param("category") PrepResourceCategory category,
                                                @Param("resourceType") PrepResourceType resourceType,
                                                @Param("search") String search,
                                                Pageable pageable);

    List<InterviewPrepResource> findTop5ByIsPublishedTrueAndIsFeaturedTrueOrderByCreatedAtDesc();
}

