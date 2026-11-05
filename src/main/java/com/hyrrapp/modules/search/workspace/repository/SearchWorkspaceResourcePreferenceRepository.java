package com.hyrrapp.modules.search.workspace.repository;

import com.hyrrapp.modules.search.workspace.entity.SearchWorkspaceResourcePreference;
import com.hyrrapp.modules.search.workspace.enums.WorkspaceResourceType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SearchWorkspaceResourcePreferenceRepository extends JpaRepository<SearchWorkspaceResourcePreference, Long> {

    Optional<SearchWorkspaceResourcePreference> findByUserIdAndResourceTypeAndResourceId(
            Long userId,
            WorkspaceResourceType resourceType,
            String resourceId
    );

    List<SearchWorkspaceResourcePreference> findByUserId(Long userId);

    List<SearchWorkspaceResourcePreference> findByUserIdAndFavoriteTrueOrderByUpdatedAtDesc(Long userId);

    List<SearchWorkspaceResourcePreference> findByUserIdAndPinnedTrueOrderByUpdatedAtDesc(Long userId);

    @Query("SELECT p FROM SearchWorkspaceResourcePreference p WHERE p.userId = :userId ORDER BY p.lastAccessedAt DESC NULLS LAST")
    List<SearchWorkspaceResourcePreference> findRecentAccessedByUser(@Param("userId") Long userId);

    long countByUserIdAndFavoriteTrue(Long userId);

    long countByUserIdAndPinnedTrue(Long userId);
}
