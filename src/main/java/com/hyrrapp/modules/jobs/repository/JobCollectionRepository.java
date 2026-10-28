package com.hyrrapp.modules.jobs.repository;

import com.hyrrapp.modules.jobs.entity.JobCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobCollectionRepository extends JpaRepository<JobCollection, Long> {

    List<JobCollection> findByUserIdOrderByCreatedAtDesc(Long userId);

    Page<JobCollection> findByUserId(Long userId, Pageable pageable);

    Optional<JobCollection> findByIdAndUserId(Long id, Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);

    void deleteByIdAndUserId(Long id, Long userId);
}
