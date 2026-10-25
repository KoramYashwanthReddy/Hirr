package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.UserProfileView;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserProfileViewRepository extends JpaRepository<UserProfileView, Long> {

    List<UserProfileView> findByViewedUserIdOrderByViewedAtDesc(Long viewedUserId);

    List<UserProfileView> findByViewedUserIdAndViewedAtAfterOrderByViewedAtDesc(Long viewedUserId, LocalDateTime after);

    long countByViewedUserId(Long viewedUserId);

    long countByViewedUserIdAndViewedAtAfter(Long viewedUserId, LocalDateTime after);

    @Query("SELECT COUNT(DISTINCT v.viewerUser.id) FROM UserProfileView v WHERE v.viewedUser.id = :viewedUserId AND v.viewerUser IS NOT NULL")
    long countDistinctViewersByViewedUserId(@Param("viewedUserId") Long viewedUserId);

    @Query("SELECT COUNT(DISTINCT v.viewerUser.id) FROM UserProfileView v WHERE v.viewedUser.id = :viewedUserId AND v.viewerUser IS NOT NULL AND v.viewedAt >= :after")
    long countDistinctViewersByViewedUserIdAndViewedAtAfter(@Param("viewedUserId") Long viewedUserId, @Param("after") LocalDateTime after);

    Optional<UserProfileView> findFirstByViewedUserIdAndViewerUserIdAndViewedAtAfter(
            Long viewedUserId, Long viewerUserId, LocalDateTime after);

    @Query("SELECT v.companyName, COUNT(v) FROM UserProfileView v WHERE v.viewedUser.id = :viewedUserId AND v.companyName IS NOT NULL GROUP BY v.companyName ORDER BY COUNT(v) DESC")
    List<Object[]> findTopViewerCompaniesByViewedUserId(@Param("viewedUserId") Long viewedUserId);
}
