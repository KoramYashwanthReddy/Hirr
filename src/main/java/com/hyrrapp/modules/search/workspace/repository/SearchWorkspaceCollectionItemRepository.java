package com.hyrrapp.modules.search.workspace.repository;

import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceCollectionItem;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SearchWorkspaceCollectionItemRepository extends JpaRepository<SearchWorkspaceCollectionItem, Long> {

    Optional<SearchWorkspaceCollectionItem> findByItemId(String itemId);

    List<SearchWorkspaceCollectionItem> findByCollectionIdOrderByDisplayOrderAsc(String collectionId);

    Optional<SearchWorkspaceCollectionItem> findByCollectionIdAndResourceTypeAndResourceId(
            String collectionId,
            WorkspaceResourceType resourceType,
            String resourceId
    );

    long countByCollectionId(String collectionId);

    @Modifying
    @Query("DELETE FROM SearchWorkspaceCollectionItem i WHERE i.collectionId = :collectionId")
    void deleteByCollectionId(@Param("collectionId") String collectionId);

    @Modifying
    @Query("DELETE FROM SearchWorkspaceCollectionItem i WHERE i.collectionId = :collectionId AND i.itemId = :itemId AND i.userId = :userId")
    void deleteByCollectionIdAndItemIdAndUserId(
            @Param("collectionId") String collectionId,
            @Param("itemId") String itemId,
            @Param("userId") Long userId
    );

    List<SearchWorkspaceCollectionItem> findByUserIdAndResourceType(Long userId, WorkspaceResourceType resourceType);
}

