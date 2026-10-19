package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.entity.Environment;
import com.hyrrapp.modules.featureflag.entity.EnvironmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EnvironmentRepository extends JpaRepository<Environment, Long> {

    Optional<Environment> findByKey(String key);

    boolean existsByKey(String key);

    Optional<Environment> findByIsDefaultTrue();

    List<Environment> findAllByStatusOrderByCreatedAtAsc(EnvironmentStatus status);

    @Query("SELECT e FROM Environment e WHERE " +
            "(:status IS NULL OR e.status = :status) AND " +
            "(CAST(:search AS string) IS NULL OR LOWER(e.name) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(e.key) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) " +
            "OR LOWER(e.description) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))")
    Page<Environment> searchEnvironments(
            @Param("status") EnvironmentStatus status,
            @Param("search") String search,
            Pageable pageable
    );

    long countByStatus(EnvironmentStatus status);
}
