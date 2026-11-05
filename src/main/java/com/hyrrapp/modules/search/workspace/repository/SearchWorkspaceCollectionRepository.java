package com.hyrrapp.modules.search.workspace.repository;

import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceCollection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SearchWorkspaceCollectionRepository extends JpaRepository<SearchWorkspaceCollection, Long> {

    Optional<SearchWorkspaceCollection> findByCollectionId(String collectionId);

    Optional<SearchWorkspaceCollection> findByCollectionIdAndUserId(String collectionId, Long userId);

    List<SearchWorkspaceCollection> findByUserIdOrderByUpdatedAtDesc(Long userId);

    Page<SearchWorkspaceCollection> findByUserId(Long userId, Pageable pageable);

    @Query("SELECT c FROM SearchWorkspaceCollection c WHERE c.userId = :userId AND " +
           "(:query IS NULL OR LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           "LOWER(c.description) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "ORDER BY c.updatedAt DESC")
    Page<SearchWorkspaceCollection> searchUserCollections(
            @Param("userId") Long userId,
            @Param("query") String query,
            Pageable pageable
    );

    long countByUserId(Long userId);
}

